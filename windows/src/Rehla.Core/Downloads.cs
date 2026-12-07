using System.Net;
using System.Net.Http.Headers;

namespace Rehla.Core;

public enum DownloadStatus { Queued, Running, Paused, Completed, Failed }

public sealed record DownloadEntry(Track Track, string ReciterId, string Url, string FilePath, long TotalBytes, long DownloadedBytes,
    DownloadStatus Status, string? Error, DateTimeOffset CreatedAt)
{
    public double Fraction => TotalBytes > 0 ? (double)DownloadedBytes / TotalBytes : 0;
}

/// <summary>
/// Downloads Surahs into Rehla's own folder. Resumes from the .part file with an HTTP Range request,
/// verifies byte count and MP3 header before renaming, and runs at most three at once.
/// </summary>
public sealed class DownloadService(AppPaths paths, HttpClient http, CatalogService catalog)
{
    public const string Part = ".part";
    private const int MaxParallel = 3, MaxAttempts = 5;
    private readonly string _file = paths.File("downloads.json");
    private readonly SemaphoreSlim _gate = new(MaxParallel, MaxParallel);
    private readonly Dictionary<string, CancellationTokenSource> _running = new();
    private Dictionary<string, DownloadEntry>? _entries;

    public event EventHandler<DownloadEntry>? Updated;
    public event EventHandler? ListChanged;

    private Dictionary<string, DownloadEntry> Entries
    {
        get
        {
            if (_entries != null) return _entries;
            _entries = (Json.Read<List<DownloadEntry>>(_file) ?? []).ToDictionary(e => e.Track.Key);
            // Anything interrupted by a crash or shutdown resumes as paused.
            foreach (var k in _entries.Keys.ToList())
                if (_entries[k].Status is DownloadStatus.Running or DownloadStatus.Queued) _entries[k] = _entries[k] with { Status = DownloadStatus.Paused };
            return _entries;
        }
    }

    public IReadOnlyList<DownloadEntry> All { get { lock (this) return Entries.Values.OrderByDescending(e => e.CreatedAt).ToList(); } }
    public DownloadEntry? Get(Track t) { lock (this) return Entries.GetValueOrDefault(t.Key); }
    public bool CanDownload(string recordingId) => catalog.Recording(recordingId)?.DownloadPolicy == DownloadPolicy.PersonalOffline;

    public string FileFor(Track t)
    {
        var rec = catalog.Recording(t.RecordingId);
        var dir = Path.Combine(paths.Audio, rec?.Provider.Key() ?? "x", rec?.ProviderRecordingId ?? t.RecordingId.Replace(':', '_'));
        return Path.Combine(dir, t.SurahId.ToString("000") + ".mp3");
    }

    /// <summary>The local file if the download finished and is still on disk; forgets missing files.</summary>
    public string? LocalFile(Track t)
    {
        var e = Get(t);
        if (e?.Status != DownloadStatus.Completed) return null;
        if (File.Exists(e.FilePath) && new FileInfo(e.FilePath).Length > 0) return e.FilePath;
        Remove([t]); return null;
    }

    public long UsedBytes() => All.Where(e => e.Status == DownloadStatus.Completed).Sum(e => e.TotalBytes);

    /// <summary>Queues tracks. Returns how many were queued; stream-only sources are skipped.</summary>
    public async Task<int> EnqueueAsync(IEnumerable<Track> tracks)
    {
        var n = 0;
        foreach (var t in tracks.Distinct())
        {
            var rec = catalog.Recording(t.RecordingId);
            if (rec == null || rec.DownloadPolicy != DownloadPolicy.PersonalOffline || !rec.Has(t.SurahId)) continue;
            var existing = Get(t);
            if (existing?.Status == DownloadStatus.Completed && File.Exists(existing.FilePath)) continue;
            var url = await catalog.AudioUrlAsync(rec, t.SurahId);
            Put(new DownloadEntry(t, rec.ReciterId, url, FileFor(t), existing?.TotalBytes ?? 0, existing?.DownloadedBytes ?? 0,
                DownloadStatus.Queued, null, existing?.CreatedAt ?? DateTimeOffset.UtcNow), list: true);
            _ = RunAsync(t);
            n++;
        }
        return n;
    }

    public void Pause(Track t)
    {
        lock (this) if (_running.Remove(t.Key, out var cts)) cts.Cancel();
        if (Get(t) is { } e && e.Status != DownloadStatus.Completed) Put(e with { Status = DownloadStatus.Paused });
    }

    public void Resume(Track t)
    {
        if (Get(t) is not { } e || e.Status == DownloadStatus.Completed) return;
        Put(e with { Status = DownloadStatus.Queued, Error = null });
        _ = RunAsync(t);
    }

    public void Remove(IEnumerable<Track> tracks)
    {
        foreach (var t in tracks)
        {
            lock (this) if (_running.Remove(t.Key, out var cts)) cts.Cancel();
            if (Get(t) is { } e) { TryDelete(e.FilePath); TryDelete(e.FilePath + Part); }
            lock (this) Entries.Remove(t.Key);
        }
        Persist(); ListChanged?.Invoke(this, EventArgs.Empty);
    }

    /// <summary>Downloads one track; awaitable for tests.</summary>
    public async Task RunAsync(Track t)
    {
        var cts = new CancellationTokenSource();
        lock (this) { if (_running.ContainsKey(t.Key)) return; _running[t.Key] = cts; }
        try
        {
            await _gate.WaitAsync(cts.Token);
            try
            {
                for (var attempt = 1; attempt <= MaxAttempts; attempt++)
                {
                    try { await DownloadOnceAsync(t, cts.Token); return; }
                    catch (OperationCanceledException) { return; }
                    catch (HttpRequestException ex) when (ex.StatusCode is { } code && (int)code is >= 400 and < 500)
                    {
                        Fail(t, $"Server responded {(int)code}", deletePart: true); return;
                    }
                    catch (InvalidDataException ex) { Fail(t, ex.Message, deletePart: true); return; }
                    catch (Exception ex) when (ex is IOException or HttpRequestException)
                    {
                        // Network dropped: keep the partial file and retry with a Range request.
                        if (attempt == MaxAttempts) { Fail(t, ex.Message, deletePart: false); return; }
                        await Task.Delay(TimeSpan.FromSeconds(Math.Min(30, 2 * attempt)), cts.Token);
                    }
                }
            }
            finally { _gate.Release(); }
        }
        catch (OperationCanceledException) { }
        finally { lock (this) _running.Remove(t.Key); }
    }

    private async Task DownloadOnceAsync(Track t, CancellationToken ct)
    {
        var e = Get(t) ?? throw new OperationCanceledException();
        var part = e.FilePath + Part;
        Directory.CreateDirectory(Path.GetDirectoryName(e.FilePath)!);
        var offset = File.Exists(part) ? new FileInfo(part).Length : 0;
        Put(e with { Status = DownloadStatus.Running, DownloadedBytes = offset });

        using var req = new HttpRequestMessage(HttpMethod.Get, e.Url);
        if (offset > 0) req.Headers.Range = new RangeHeaderValue(offset, null);
        using var resp = await http.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct);
        if (resp.StatusCode != HttpStatusCode.RequestedRangeNotSatisfiable)
        {
            resp.EnsureSuccessStatusCode();
            var append = resp.StatusCode == HttpStatusCode.PartialContent && offset > 0;
            if (!append) offset = 0;
            var length = resp.Content.Headers.ContentLength;
            var total = length is > 0 ? offset + length.Value : e.TotalBytes;
            await using (var input = await resp.Content.ReadAsStreamAsync(ct))
            await using (var output = new FileStream(part, append ? FileMode.Append : FileMode.Create, FileAccess.Write, FileShare.None, 1 << 16, true))
            {
                var buf = new byte[1 << 16]; var done = offset; var last = DateTime.UtcNow; int n;
                while ((n = await input.ReadAsync(buf, ct)) > 0)
                {
                    await output.WriteAsync(buf.AsMemory(0, n), ct);
                    done += n;
                    if ((DateTime.UtcNow - last).TotalMilliseconds > 300) { last = DateTime.UtcNow; Put(Get(t)! with { DownloadedBytes = done, TotalBytes = total }, persist: false); }
                }
                await output.FlushAsync(ct);
                if (total > 0 && done != total) throw new IOException($"Incomplete file: {done} of {total} bytes");
            }
        }
        if (!LooksLikeMp3(part)) throw new InvalidDataException("The file received is not valid audio");
        File.Move(part, e.FilePath, overwrite: true);
        var size = new FileInfo(e.FilePath).Length;
        Put(Get(t)! with { Status = DownloadStatus.Completed, DownloadedBytes = size, TotalBytes = size, Error = null });
    }

    private void Fail(Track t, string message, bool deletePart)
    {
        if (Get(t) is not { } e) return;
        if (deletePart) TryDelete(e.FilePath + Part);
        Put(e with { Status = DownloadStatus.Failed, Error = message, DownloadedBytes = deletePart ? 0 : e.DownloadedBytes });
    }

    /// <summary>ID3v2 tag or an MPEG audio frame sync at the start of the file.</summary>
    public static bool LooksLikeMp3(string path)
    {
        if (!File.Exists(path) || new FileInfo(path).Length < 4) return false;
        Span<byte> h = stackalloc byte[3];
        using var f = File.OpenRead(path);
        if (f.Read(h) < 3) return false;
        return (h[0] == 'I' && h[1] == 'D' && h[2] == '3') || (h[0] == 0xFF && (h[1] & 0xE0) == 0xE0);
    }

    private void Put(DownloadEntry e, bool persist = true, bool list = false)
    {
        lock (this) Entries[e.Track.Key] = e;
        if (persist) Persist();
        Updated?.Invoke(this, e);
        if (list) ListChanged?.Invoke(this, EventArgs.Empty);
    }

    private void Persist() { List<DownloadEntry> snapshot; lock (this) snapshot = Entries.Values.ToList(); lock (_file) Json.Write(_file, snapshot); }
    private static void TryDelete(string p) { try { File.Delete(p); } catch (IOException) { } }
}

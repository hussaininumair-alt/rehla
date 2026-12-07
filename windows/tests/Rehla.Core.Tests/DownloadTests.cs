using System.Net;
using System.Net.Sockets;
using Rehla.Core;
using Xunit;

namespace Rehla.Core.Tests;

/// <summary>The download engine against a local HTTP server: full download, Range resume, rejection of non-audio and 4xx.</summary>
public class DownloadTests : IDisposable
{
    private readonly HttpListener _server = new();
    private readonly string _base;
    private Func<HttpListenerContext, Task> _handler = _ => Task.CompletedTask;
    private static readonly byte[] Audio = [(byte)'I', (byte)'D', (byte)'3', .. Enumerable.Range(0, 200_000).Select(i => (byte)(i * 31))];

    public DownloadTests()
    {
        var l = new TcpListener(IPAddress.Loopback, 0); l.Start(); var port = ((IPEndPoint)l.LocalEndpoint).Port; l.Stop();
        _base = $"http://127.0.0.1:{port}/";
        _server.Prefixes.Add(_base); _server.Start();
        _ = Task.Run(async () => { while (_server.IsListening) { try { var c = await _server.GetContextAsync(); await _handler(c); } catch { } } });
    }
    public void Dispose() => _server.Close();

    private (DownloadService svc, Track t) Setup()
    {
        var paths = Fx.Paths();
        var rec = new Recording("mp3quran:1:1", "mp3quran:1", ProviderId.Mp3Quran, "1", Curation.Hafs, "Hafs", "حفص", RecitationStyle.Murattal, "", "", [1], _base, DownloadPolicy.PersonalOffline);
        var catalog = new CatalogService(paths, [new FakeProvider([new Reciter("mp3quran:1", "Test", "اختبار", [rec])])]);
        catalog.RefreshAsync().Wait();
        return (new DownloadService(paths, new HttpClient(), catalog), new Track(rec.Id, 1));
    }

    private static async Task Send(HttpListenerContext c, byte[] body, int status = 200, long? contentLength = null, Action<HttpListenerResponse>? extra = null)
    {
        c.Response.StatusCode = status; extra?.Invoke(c.Response);
        c.Response.ContentLength64 = contentLength ?? body.Length;
        try { await c.Response.OutputStream.WriteAsync(body); c.Response.Close(); } catch { c.Response.Abort(); }
    }

    [Fact] public async Task DownloadsVerifiesAndFinalises()
    {
        _handler = c => Send(c, Audio);
        var (svc, t) = Setup();
        await svc.EnqueueAsync([t]); await svc.RunAsync(t);
        await WaitFor(() => svc.Get(t)?.Status == DownloadStatus.Completed);
        Assert.Equal(Audio, File.ReadAllBytes(svc.LocalFile(t)!));
        Assert.False(File.Exists(svc.FileFor(t) + DownloadService.Part));
    }

    [Fact] public async Task InterruptedDownloadResumesWithRange()
    {
        var (svc, t) = Setup();
        var have = 80_000;
        Directory.CreateDirectory(Path.GetDirectoryName(svc.FileFor(t))!);
        File.WriteAllBytes(svc.FileFor(t) + DownloadService.Part, Audio[..have]); // as left by a dropped connection
        string? range = null;
        _handler = c =>
        {
            range = c.Request.Headers["Range"];
            return Send(c, Audio[have..], 206, extra: r => r.AddHeader("Content-Range", $"bytes {have}-{Audio.Length - 1}/{Audio.Length}"));
        };
        await svc.EnqueueAsync([t]);
        await WaitFor(() => svc.Get(t)?.Status == DownloadStatus.Completed);
        Assert.Equal($"bytes={have}-", range);
        Assert.Equal(Audio, File.ReadAllBytes(svc.LocalFile(t)!));
    }

    [Fact] public async Task NonAudioIsRejected()
    {
        _handler = c => Send(c, "<html>Not found</html>"u8.ToArray());
        var (svc, t) = Setup();
        await svc.EnqueueAsync([t]);
        await WaitFor(() => svc.Get(t)?.Status == DownloadStatus.Failed);
        Assert.Null(svc.LocalFile(t));
    }

    [Fact] public async Task ClientErrorsFailWithoutRetrying()
    {
        var hits = 0;
        _handler = c => { hits++; return Send(c, [], 404); };
        var (svc, t) = Setup();
        await svc.EnqueueAsync([t]);
        await WaitFor(() => svc.Get(t)?.Status == DownloadStatus.Failed);
        Assert.Equal(1, hits);
    }

    private static async Task WaitFor(Func<bool> cond)
    {
        for (var i = 0; i < 200 && !cond(); i++) await Task.Delay(50);
        Assert.True(cond(), "condition not reached");
    }

    private sealed class FakeProvider(IReadOnlyList<Reciter> reciters) : IAudioProvider
    {
        public ProviderId Id => ProviderId.Mp3Quran;
        public Task<IReadOnlyList<Reciter>> FetchCatalogueAsync(CancellationToken ct = default) => Task.FromResult(reciters);
        public Task<string> AudioUrlAsync(Recording r, int surah, CancellationToken ct = default) => Task.FromResult(r.Server + surah.ToString("000") + ".mp3");
    }
}

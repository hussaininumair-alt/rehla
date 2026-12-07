using Microsoft.UI.Dispatching;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Windows.Media;
using Windows.Media.Core;
using Windows.Media.Playback;

namespace Rehla.Windows.Services;

/// <summary>
/// Playback on Windows' own MediaPlayer. A MediaPlaybackList holds the queue; Windows wires up the
/// System Media Transport Controls, so media keys, headset buttons and the Windows media flyout work.
/// Events are raised on the UI thread.
/// </summary>
public sealed class PlaybackService
{
    private readonly DispatcherQueue _ui;
    private readonly MediaPlayer _mp = new() { AudioCategory = MediaPlayerAudioCategory.Media };
    private readonly MediaPlaybackList _list = new() { MaxPlayedItemsToKeepOpen = 2 };
    private readonly List<Track> _queue = [];
    private readonly DispatcherQueueTimer _saver;
    private DispatcherQueueTimer? _sleep;

    public event EventHandler? StateChanged;
    public Track? Current { get; private set; }
    public int CurrentIndex => (int)_list.CurrentItemIndex;
    public IReadOnlyList<Track> Queue => _queue;
    public bool IsPlaying => _mp.PlaybackSession.PlaybackState == MediaPlaybackState.Playing;
    public bool IsBuffering => _mp.PlaybackSession.PlaybackState is MediaPlaybackState.Buffering or MediaPlaybackState.Opening;
    public TimeSpan Position => _mp.PlaybackSession.Position;
    public TimeSpan Duration => _mp.PlaybackSession.NaturalDuration;
    public RepeatSetting Repeat { get; private set; }
    public bool Shuffle => _list.ShuffleEnabled;
    public double Speed => _mp.PlaybackSession.PlaybackRate;
    public double Volume { get => _mp.Volume; set { _mp.Volume = value; AppServices.Settings.Update(s => s with { Volume = value }); } }
    public DateTimeOffset? SleepAt { get; private set; }
    public bool SleepAtEndOfSurah { get; private set; }

    public PlaybackService(DispatcherQueue ui)
    {
        _ui = ui;
        var s = AppServices.Settings.Value;
        _mp.Volume = s.Volume;
        _mp.PlaybackSession.PlaybackRate = s.PlaybackSpeed;
        SetRepeat(s.Repeat);
        _mp.PlaybackSession.PlaybackStateChanged += (_, _) => Raise();
        _list.CurrentItemChanged += OnItemChanged;
        _saver = ui.CreateTimer();
        _saver.Interval = TimeSpan.FromSeconds(5);
        _saver.Tick += (_, _) => SaveProgress();
        _saver.Start();
    }

    private void Raise() => _ui.TryEnqueue(() => StateChanged?.Invoke(this, EventArgs.Empty));

    private void OnItemChanged(MediaPlaybackList sender, CurrentMediaPlaybackItemChangedEventArgs args)
    {
        _ui.TryEnqueue(() =>
        {
            var endOfStream = args.Reason == MediaPlaybackItemChangedReason.EndOfStream;
            if (endOfStream && Repeat == RepeatSetting.One && args.OldItem != null)
            {
                // Repeat this Surah: step back to the item that just finished.
                var i = _list.Items.IndexOf(args.OldItem);
                if (i >= 0) { _list.MoveTo((uint)i); return; }
            }
            if (endOfStream && (SleepAtEndOfSurah || !AppServices.Settings.Value.AutoplayNext))
            {
                SleepAtEndOfSurah = false;
                _mp.Pause();
            }
            Current = args.NewItem?.Source.CustomProperties["track"] is string k ? Track.FromKey(k) : null;
            if (Current is { } t) AppServices.Library.RecordPlay(t);
            Raise();
        });
    }

    private async Task<MediaPlaybackItem?> ItemAsync(Track t)
    {
        var rec = AppServices.Catalog.Recording(t.RecordingId);
        if (rec == null || !rec.Has(t.SurahId)) return null;
        var local = AppServices.Downloads.LocalFile(t);
        Uri uri;
        try { uri = local != null ? new Uri(local) : new Uri(await AppServices.Catalog.AudioUrlAsync(rec, t.SurahId)); }
        catch (Exception e) when (e is HttpRequestException or InvalidOperationException or TaskCanceledException) { return null; }
        var source = MediaSource.CreateFromUri(uri);
        source.CustomProperties["track"] = t.Key;
        var item = new MediaPlaybackItem(source);
        var surah = AppServices.Surahs.Get(t.SurahId);
        var reciter = AppServices.Catalog.Reciter(rec.ReciterId);
        var props = item.GetDisplayProperties();
        props.Type = MediaPlaybackType.Music;
        props.MusicProperties.Title = surah?.NameSimple ?? "";
        props.MusicProperties.Artist = reciter?.NameEn ?? "";
        props.MusicProperties.AlbumTitle = rec.Label(false);
        props.MusicProperties.TrackNumber = (uint)t.SurahId;
        if (surah != null)
            props.Thumbnail = global::Windows.Storage.Streams.RandomAccessStreamReference.CreateFromUri(
                new Uri(Path.Combine(AppContext.BaseDirectory, "Assets", "Art", Art.SurahFile(surah.Id, surah.IsMakki, false))));
        item.ApplyDisplayProperties(props);
        return item;
    }

    /// <summary>Replaces the queue and starts at <paramref name="start"/>; with <paramref name="resume"/>, continues from the saved position.</summary>
    public async Task PlayAsync(IReadOnlyList<Track> tracks, int start = 0, bool resume = false, TimeSpan? at = null)
    {
        if (tracks.Count == 0) return;
        start = Math.Clamp(start, 0, tracks.Count - 1);
        var first = await ItemAsync(tracks[start]);
        if (first == null) { Messages.Show("This recording couldn't be loaded right now."); return; }
        _mp.Pause();
        _list.Items.Clear(); _queue.Clear();
        _list.Items.Add(first); _queue.Add(tracks[start]);
        _mp.Source = _list;
        var position = at ?? (resume && AppServices.Library.ProgressFor(tracks[start]) is { } p && p.PositionMs < p.DurationMs - 5000
            ? TimeSpan.FromMilliseconds(p.PositionMs) : TimeSpan.Zero);
        if (position > TimeSpan.Zero)
        {
            void Opened(MediaPlayer m, object _) { m.MediaOpened -= Opened; m.PlaybackSession.Position = position; }
            _mp.MediaOpened += Opened;
        }
        _mp.Play();
        // Resolve the rest after playback has started.
        for (var i = start + 1; i < tracks.Count; i++) if (await ItemAsync(tracks[i]) is { } it) { _list.Items.Add(it); _queue.Add(tracks[i]); }
        for (var i = start - 1; i >= 0; i--) if (await ItemAsync(tracks[i]) is { } it) { _list.Items.Insert(0, it); _queue.Insert(0, tracks[i]); }
        Raise();
    }

    public async Task PlayNextAsync(IEnumerable<Track> tracks)
    {
        if (_list.Items.Count == 0) { await PlayAsync(tracks.ToList()); return; }
        var at = CurrentIndex + 1;
        foreach (var t in tracks) if (await ItemAsync(t) is { } it) { _list.Items.Insert(at, it); _queue.Insert(at, t); at++; }
        Messages.Show("Playing next"); Raise();
    }

    public async Task AddToQueueAsync(IEnumerable<Track> tracks)
    {
        if (_list.Items.Count == 0) { await PlayAsync(tracks.ToList()); return; }
        foreach (var t in tracks) if (await ItemAsync(t) is { } it) { _list.Items.Add(it); _queue.Add(t); }
        Messages.Show("Added to queue"); Raise();
    }

    public void TogglePlay() { if (IsPlaying) _mp.Pause(); else _mp.Play(); }
    public void Next() => _list.MoveNext();
    /// <summary>Restarts the current Surah if more than 3 seconds in, otherwise goes back one.</summary>
    public void Previous() { if (Position > TimeSpan.FromSeconds(3) || CurrentIndex == 0) Seek(TimeSpan.Zero); else _list.MovePrevious(); }
    public void Seek(TimeSpan to) => _mp.PlaybackSession.Position = to;
    public void SkipBy(int seconds) => Seek(TimeSpan.FromSeconds(Math.Max(0, Position.TotalSeconds + seconds)));
    public void SkipTo(int index) { if (index >= 0 && index < _list.Items.Count) { _list.MoveTo((uint)index); _mp.Play(); } }

    public void SetSpeed(double rate)
    {
        _mp.PlaybackSession.PlaybackRate = rate;
        AppServices.Settings.Update(s => s with { PlaybackSpeed = rate });
        Raise();
    }

    public void SetRepeat(RepeatSetting r)
    {
        Repeat = r;
        _list.AutoRepeatEnabled = r == RepeatSetting.All;
        AppServices.Settings.Update(s => s with { Repeat = r });
        Raise();
    }

    public void SetShuffle(bool on) { _list.ShuffleEnabled = on; Raise(); }

    public void RemoveAt(int index)
    {
        if (index < 0 || index >= _list.Items.Count || index == CurrentIndex) return;
        _list.Items.RemoveAt(index); _queue.RemoveAt(index); Raise();
    }

    public void Move(int from, int to)
    {
        if (from == to || from < 0 || to < 0 || from >= _list.Items.Count || to >= _list.Items.Count || from == CurrentIndex) return;
        var item = _list.Items[from]; var t = _queue[from];
        _list.Items.RemoveAt(from); _queue.RemoveAt(from);
        _list.Items.Insert(to, item); _queue.Insert(to, t);
        Raise();
    }

    public void ClearUpcoming()
    {
        while (_list.Items.Count > CurrentIndex + 1) { _list.Items.RemoveAt(_list.Items.Count - 1); _queue.RemoveAt(_queue.Count - 1); }
        Raise();
    }

    /// <summary>Pauses after <paramref name="minutes"/>; 0 pauses at the end of the current Surah; null cancels.</summary>
    public void SetSleepTimer(int? minutes)
    {
        _sleep?.Stop(); _sleep = null; SleepAt = null; SleepAtEndOfSurah = false;
        if (minutes == 0) SleepAtEndOfSurah = true;
        else if (minutes is > 0)
        {
            SleepAt = DateTimeOffset.Now.AddMinutes(minutes.Value);
            _sleep = _ui.CreateTimer();
            _sleep.Interval = TimeSpan.FromMinutes(minutes.Value);
            _sleep.IsRepeating = false;
            _sleep.Tick += (_, _) => { _mp.Pause(); SleepAt = null; Raise(); };
            _sleep.Start();
        }
        Raise();
    }

    private void SaveProgress()
    {
        if (Current is { } t && IsPlaying && Position > TimeSpan.Zero)
            AppServices.Library.SaveProgress(t, (long)Position.TotalMilliseconds, (long)Duration.TotalMilliseconds);
    }
}

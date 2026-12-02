# Rehla (رحلة)

A Quran listening and reading app for Android: a large catalogue of reciters, background playback, real offline downloads and on-device prayer times. English and Arabic (full RTL).

## Build

Requirements: JDK 17+, Android SDK 36.

```
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # unit, integration and screenshot tests
python3 tools/strings.py              # regenerate en/ar strings (edit this file, not strings.xml)
```

Optional: `-PsupportEmail=you@example.com` shows a Contact row in Settings.

## Stack

Kotlin · Jetpack Compose (Material 3, custom theme) · Media3 ExoPlayer + MediaSessionService · Room · WorkManager · DataStore · Hilt · OkHttp + kotlinx.serialization · Adhan (prayer times).

## Layout

| Package | What it does |
|---|---|
| `data/provider` | One class per audio source (`Mp3QuranProvider`, `QuranComProvider`) mapped to a shared `Reciter`/`Recording` model |
| `data/repo` | Catalogue (cached in Room, refreshed every 3 days), library, Surah metadata, curation |
| `playback` | `PlaybackService` (ExoPlayer, MediaSession, audio focus, progress saving) and `PlayerController` (UI-facing state) |
| `download` | `DownloadRepository` + `DownloadWorker`: resumable (HTTP Range), verified, app-private storage |
| `prayer` | `PrayerCalculator` (Adhan, Umm al-Qura Hijri), location, notification alarms |
| `ui` | Compose screens; `AppViewModel` holds shared actions |

## Content and licensing

- **MP3Quran.net**: ~244 reciters, ~299 recordings, each with the provider's own riwayah and style. Audio URL layout (`{server}{NNN}.mp3`) was verified against the live CDN.
- **Quran.com (Quran Foundation)**: extra recordings attached to the same reciters via a hand-checked ID table. Stream only.
- **Download rights are not confirmed in writing by either provider.** MP3Quran is set to `PersonalOffline` (files stay in app-private storage, never re-hosted) because it offers downloads on its own site. Quran.com is `StreamOnly`. Confirm with both before a commercial release. A single line in each provider class changes the policy.
- No reciter portraits are shown, because providers publish none with clear licences. Reciters appear as typographic monograms.
- Mahmoud Al-Khalidi, from the priority list, is not published by any connected provider, so he does not appear.

## Testing

No emulator was available where this was built, so playback, notifications and location have **not yet been run on a device**. Covered by tests:

- Provider mapping over captured real API responses (`src/test/resources`)
- Prayer times vs AlAdhan for 6 cities × 6 methods × 3 seasons (108 times, all within 3 min)
- Download worker: full download, resume after dropped connection, non-audio rejection, 4xx handling
- Search normalisation (Arabic/Latin)
- Screenshots of 13 screens (`screenshots/`, Robolectric + Roborazzi)

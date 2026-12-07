# Rehla for Windows

A native Windows 11 app (WinUI 3, Windows App SDK) that shares its data and logic with the Android app.

- `src/Rehla.Core` holds the catalogue, providers, downloads, Quran text, prayer times and stores. It is plain .NET 8 and is tested on any OS.
- `src/Rehla.Windows` is the WinUI 3 app: Mica, a custom title bar with search, NavigationView, context menus everywhere, and a player bar with queue, speed, sleep-timer and volume flyouts. Playback uses Windows' MediaPlayer, so media keys and the Windows media flyout work.
- `tests/Rehla.Core.Tests` holds the tests. Run them with `dotnet test tests/Rehla.Core.Tests`.

Builds come from GitHub Actions (`.github/workflows/windows.yml`). Each push to `main` publishes a pre-release with x64 and ARM64 zips. Unzip one and run `Rehla.exe`; nothing needs installing.

To build locally on Windows with the .NET 8 SDK:

    dotnet publish src/Rehla.Windows -c Release -r win-x64 -p:Platform=x64 -o out

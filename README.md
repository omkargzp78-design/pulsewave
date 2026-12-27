# PulseWave

Open-source, Material 3 music player for **Android** and **Windows Desktop** built with Kotlin Multiplatform and Compose Multiplatform (`1.13.0`).

> **Disclaimer:** PulseWave is an independent, unofficial third-party music client. It is not affiliated with, endorsed by, or connected to YouTube, Google, or LRCLIB in any way. Users are responsible for complying with applicable terms of service and copyright laws in their jurisdiction.

## Features
- **Adaptive Material 3 UI**
  - Android: bottom navigation bar + docked mini-player
  - Windows Desktop: left navigation rail + full bottom player bar
  - Themes: **System**, **Dark**, and **Pure Black OLED** (`#000000` background, `#0D0D0D` surfaces)
  - Dynamic album-art accent colors in Now Playing (respects Pure Black OLED surfaces)
- **Unified Local + Streaming Playback**
  - Android: `Media3 ExoPlayer` + `MediaSessionService`, audio focus, lockscreen/notification controls, `MediaStore` scanner
  - Windows Desktop: JVM audio playback engine, local `Music` folder scanner, system tray controls, and keyboard media shortcuts
  - Full queue management (play, pause, seek, next, previous, shuffle, repeat modes)
- **YouTube Music Search & Streaming (InnerTube)**
  - Search songs, albums, and artists
  - Stream URL resolution with multi-client fallback, visitor-data bootstrap, range probe, expiry refresh, and IPv4 fallback
- **Synced Lyrics (LRCLIB)**
  - Automatic synced lyrics lookup with title cleaning, fuzzy duration matching, and auto-scrolling highlight
- **Local Persistence**
  - Favorites, custom playlists, and user preferences (theme, audio quality)
- **Diagnostics**
  - 500-line rolling `DebugLogger` with a **Copy Debug Log** button in Settings

## Project Structure
- `composeApp/src/commonMain` — Shared Compose UI, state, InnerTube client, LRCLIB parser, persistence, theme, `DebugLogger`
- `composeApp/src/androidMain` — Android Media3 playback engine, `MediaStore` scanner, clipboard, and platform hooks
- `composeApp/src/desktopMain` — Windows JVM audio engine, local folder scanner, system tray, and desktop window configuration
- `docs/BITCHORD_NOTES.md` — Architectural reference notes

## Attribution
PulseWave is licensed under the **GNU General Public License v3.0** (`LICENSE`).
Architectural inspiration and adapted design patterns (Media3 `PlaybackService` lifecycle, InnerTube multi-client stream resolution / IPv4 fallback, and LRCLIB synced lyrics parsing) are gratefully attributed to [TeamBitChord/BitChord](https://github.com/TeamBitChord/BitChord).

## Building
Lightweight local compile checks (recommended):
```bash
./gradlew :composeApp:compileKotlinDesktop
# If Android SDK is configured:
./gradlew :composeApp:compileDebugKotlinAndroid
```
Release artifacts (Android `arm64-v8a` + universal APK, and Windows x64 `.msi`) are built automatically via GitHub Actions (`.github/workflows/release.yml`).

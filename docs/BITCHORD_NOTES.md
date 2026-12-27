# Architectural Notes from TeamBitChord/BitChord

> Reference: `https://github.com/TeamBitChord/BitChord` (GNU GPL-3.0).  
> Extracted from a temporary shallow clone (deleted after inspection). Only architectural patterns were studied; no upstream binaries, Android TV/Wear OS/Go/C++ modules, or copyrighted branding were copied.

## 1. Android Media3 `PlaybackService`
- File inspected: `app/src/main/java/com/music/bitchord/playback/PlaybackService.kt`
- Uses **Media3 `ExoPlayer`** wrapped inside a foreground media service (`MediaSessionService` / `MediaLibraryService`) for continuous background playback, lockscreen controls, and notification actions.
- Configures `AudioAttributes` for music playback so audio focus and headset unplug pauses are handled natively by ExoPlayer.
- Uses a `ForwardingPlayer` / custom session callbacks to support queue actions, shuffle/repeat, and session commands cleanly across UI and media notifications.
- Surface errors from `Player.Listener.onPlayerError` into structured logging so playback failures remain diagnosable without crashing the service.
- **PulseWave adaptation:** Keep it lean and focused — `MediaSessionService` + `ExoPlayer` + `OkHttpDataSource` (for streaming headers) + `DefaultDataSource` (for `content://` local `MediaStore` URIs) + audio focus + `DebugLogger` error reporting.

## 2. InnerTube Search & Stream Resolution
- Files inspected:
  - `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/Innertube.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/InnertubeParser.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/StreamResolver.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/PlayerClient.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/YouTubeAddressFamily.kt`
- **Search & Browse:** Uses `WEB_REMIX` (`clientName = "WEB_REMIX"`, client ID `"67"`) against `https://music.youtube.com/youtubei/v1/search`. Results arrive in `musicResponsiveListItemRenderer` (and `musicCardShelfRenderer` for top results). Browse items (`album`/`artist`/`playlist`) carry `browseId` and must be checked before track `videoId` so albums are not misread as single tracks.
- **Visitor Data:** Fetching a `visitorData` token from `https://www.youtube.com/sw.js_data` (or browsing response context) prevents anonymous `player` calls from being immediately rejected with `LOGIN_REQUIRED` or silently serving 403 audio URLs.
- **Stream Resolution & Client Headers:** `googlevideo.com` URLs are tied to the client identity (`c=`, `cver=`) that minted them. Media fetches must repeat the matching `User-Agent` (and `Origin`/`Referer` for browser-shaped clients; omitted for native app clients like `ANDROID_VR`/`ANDROID`/`IOS`).
- **Probe Before Playback:** Before handing a resolved URL to the player or caching it, BitChord runs a small `Range` byte probe verifying HTTP 2xx, `Content-Type: audio/*`, and actual readable bytes — catching dead/403/interstitial URLs early.
- **IPv4 Fallback:** Dual-stack networks can mint a stream URL over IPv6 and fetch `googlevideo.com` over IPv4 (or vice versa), causing HTTP 403. On refusal, retry with YouTube hosts (`youtube.com`, `youtubei.googleapis.com`, `googlevideo.com`) pinned to IPv4 and evict idle connections; remember the preference per network if it succeeds.
- **URL Expiry / Refresh:** Stream URLs carry expiration parameters; cache with conservative TTL and re-resolve transparently when a URL expires or returns 403/410.
- **PulseWave adaptation:** Pure Kotlin `commonMain` `YouTubeMusicSource` + `StreamResolver` using Ktor + `kotlinx.serialization`, multi-client fallback (`ANDROID_VR`, `IOS`, `ANDROID_MUSIC`, `WEB_REMIX`), `visitorData` bootstrap, lightweight range probe, URL cache with expiry + forced refresh on 403, and IPv4 fallback hook provided by JVM platforms via `DebugLogger`-instrumented HTTP client config.

## 3. LRCLIB Synced Lyrics Parser
- File inspected: `shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/lyrics/LrcLib.kt`
- Base URL: `https://lrclib.net/api` (free, keyless, requires a descriptive `User-Agent`).
- Two-stage lookup:
  1. Exact `/get?track_name=...&artist_name=...&duration=...`
  2. Fuzzy `/search?track_name=...&artist_name=...` picking the candidate with `syncedLyrics` whose `duration` is closest to the playing track's duration.
- Cleans noisy YouTube titles before lookup (strips `(From ...)`, `(Lyrical)`, `| Official Video`, etc.).
- LRC parsing handles:
  - `[mm:ss.xx]` (centiseconds × 10) and `[mm:ss.xxx]` (milliseconds) timestamps
  - Repeated chorus lines with multiple leading stamps (`[00:12.00][00:45.00]Chorus`)
  - Optional trailing blank stamps as outro/instrumental breaks (filtering short silence gaps < `MIN_GAP_MS`)
  - Sorting by timestamp ascending and inserting an intro blank line if the first lyric starts late.
- **PulseWave adaptation:** Implement a clean pure-Kotlin `LrcLibClient` and `LrcParser` in `commonMain` supporting both synced LRC and plain-lyrics fallback, cached in memory + local persistence.

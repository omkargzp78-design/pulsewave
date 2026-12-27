# PulseWave Handoff

- **Completed:**
  - Milestone 0: Governance, GPL-3.0 LICENSE, `docs/BITCHORD_NOTES.md`, KMP + CMP 1.13.0 scaffold, OLED theme, `DebugLogger`, Gradle 9.6.0 wrapper, CI workflow.
  - Milestone 1: Real local audio engines (Android Media3 `ExoPlayer` + `MediaSessionService` + `MediaStore`; Windows OpenJFX `MediaPlayer` + optional `mpv` fallback + local `Music` scanner).
  - Milestone 2: InnerTube `YouTubeMusicSource` + `StreamResolver` (multi-client fallback, `visitorData`, range probe, URL expiry refresh, IPv4 DNS fallback) wired into `Home` & `Search`.
  - Milestone 3: Expandable `NowPlayingScreen` (dynamic accent respecting OLED `#000000`, LRCLIB synced lyrics with auto-scroll, queue drawer), JSON file persistence (favorites, playlists, settings), IPv4 toggle, Windows system tray + `Ctrl+Space/Arrows` media shortcuts.
- **Next:** Milestone 4 — Create `omkargzp78-design/pulsewave`, push `main`, trigger `release.yml`, inspect logs, and fix until BOTH Android APK & Windows MSI build green.
- **Resume:** Say `"continue"` to pick up at Milestone 4.

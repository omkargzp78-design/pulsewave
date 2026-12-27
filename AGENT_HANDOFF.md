# PulseWave Handoff

- **Version:** `1.1.0` (versionCode `2`)
- **What changed in v1.1.0:**
  - Fixed Windows HTTP 403 playback bug via embedded loopback `DesktopStreamProxy` (`127.0.0.1` + OkHttp header injection + HTTP 206 seeking) and Android redirect header bug via `.googlevideo.com` suffix matching in `AndroidStreamHeaders`.
  - Expanded InnerTube backend: `fetchHomeShelves`, `fetchExplore` + Moods/Genres, `browseCollection` (Albums/Artists/Playlists), filtered `search` + suggestions, `/next` autoplay radio, `TVHTML5_SIMPLY_EMBEDDED_PLAYER` + `ANDROID` + progressive fallback formats.
  - Added real offline Downloads (`DownloadManager` / local `.m4a` storage + instant offline playback), History persistence, Sleep Timer, Playback Speed (`0.5×–2.0×`), Autoplay toggle, Skip Silence, Crossfade, EQ presets, Stats for Nerds, per-song LRCLIB timing offset.
  - Rebuilt desktop UI to match BitChord-PC layout (top transport header with centered Now-Playing capsule, left sidebar with search/nav/playlists, horizontal square album-art carousels, right slide-in Lyrics & Queue drawer) + compact Android shell with History/Downloads/Settings access.
- **Output folder:** `d:\Projects\PsychMusic\build\` (CI artifacts downloaded once `v1.1.0` finishes green).

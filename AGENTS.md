# PulseWave — Agent Rules & Project Configuration

## Project Config
- **APP_NAME:** PulseWave
- **REPO_NAME:** `pulsewave`
- **PACKAGE_ID:** `io.github.omkargzp78.pulsewave`
- **GITHUB_OWNER:** `omkargzp78-design`
- **LICENSE:** GNU GPL-3.0
- **UPSTREAM_REF:** `https://github.com/TeamBitChord/BitChord`

## Hard Rules
1. **Platforms ONLY:** Android (`minSdk = 26`, `targetSdk = 35`, `arm64-v8a` + universal APK) and Windows Desktop (JVM x64 `.msi`). Never add iOS, macOS, Linux, Web/Wasm, Android TV, Wear OS, Go backends, or C++/NDK modules.
2. **Stack:** Kotlin Multiplatform + Compose Multiplatform `1.13.0` + Material 3 + JDK 21 + `gradle/libs.versions.toml`. Never randomly upgrade versions to silence errors.
3. **Clean Separation:** Keep ~85% of code in `commonMain`. Zero `android.*`, `androidx.media3.*`, or Windows-only imports in `commonMain`.
4. **Windows Fixes:** Always set `System.setProperty("skiko.rendering.windows.direct3DSynchronousLiveResize", "true")` before opening the desktop `Window`, and keep Windows MSI `packageVersion` strictly numeric `MAJOR.MINOR.PATCH`.
5. **UI Standards:** Adaptive Material 3 (Android bottom nav + docked mini-player; Windows left nav rail + full bottom player bar), System / Dark / Pure Black OLED (`#000000` background, `#0D0D0D` surfaces) themes, zero heavy full-screen blur shaders by default, and a working **"Copy Debug Log"** button in Settings backed by a 500-line rolling `DebugLogger`.
6. **Hardware Safety:** Keep local disk and RAM light. NEVER run `packageMsi`, `packageReleaseMsi`, or `assembleRelease` locally. Run only lightweight compile checks locally (`:composeApp:compileKotlinDesktop`, and `:composeApp:compileDebugKotlinAndroid` if Android SDK exists) and let GitHub Actions build all APKs and MSIs. Never recursively search `.gradle/`, `build/`, or external repos.
7. **GPL-3.0 Compliance:** Include GNU GPL-3.0 `LICENSE`, attribute inspiration/adapted patterns to `TeamBitChord/BitChord` in `README.md` and relevant file headers, and include a standard third-party client disclaimer.

## Architecture Notes
- Shared UI, state, repositories, InnerTube client, LRCLIB client, persistence schema, and `DebugLogger` live in `composeApp/src/commonMain`.
- Android-specific Media3 `ExoPlayer` + `MediaSessionService`, `MediaStore` scanner, clipboard, and platform hooks live in `androidMain` (and `:androidApp` if AGP 9 requires split app module).
- Windows Desktop JVM audio engine, local `Music` folder scanner, system tray, clipboard, and keyboard media controls live in `composeApp/src/desktopMain`.
- `composeApp` keeps `desktop` (`jvm("desktop")`) and Android targets cleanly separated via `expect`/`actual` and interface injection (`AudioPlayerEngine`, `LocalMusicScanner`, `PlatformServices`).

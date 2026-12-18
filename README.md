# PES 2017 Android Launcher

Experimental Android ARM64 launcher with a Termux-based Windows x86 compatibility-runtime bridge for a legally obtained PES 2017 installation.

> **Current build:** v0.5.0. The launcher validates the game executable and core CPK headers, provides graphics/FPS controls, installs a Hangover-Wine/FEX/DXVK runtime in Termux, and sends the game launch command through Termux's documented RUN_COMMAND API. This is a compatibility-layer route, not a static native ARM64 recompilation of PES 2017.

## Launcher features
- Android Storage Access Framework folder picker with persisted folder access.
- Recursive search for `PES2017.exe`, `dt00_win.cpk`, and `dt10_win.cpk`.
- Validation of MZ/PE signature, PE32/x86 machine and optional-header type, and CPK signatures.
- Saved graphics profile, render resolution, render scale, and FPS limit.
- Export of `pes2017_launcher.ini` to the selected folder.
- One-tap Termux runtime installer for Hangover-Wine, Hangover FEX i386 backend, Termux:X11 companion package, Turnip/Vulkan tools, and DXVK D3D9.
- Launch bridge through Termux RUN_COMMAND with explicit user-granted permission and returned command exit status.
- Launch script validates executable path, game CPKs, runtime files, DLL hashes, and Vulkan version before invoking Wine.
- DXVK configuration, log files, and state cache are kept under the Termux runtime directory; game files and existing `dxvk.conf` are not overwritten by the launcher.

## Runtime architecture
`PES2017.exe` is a 32-bit x86 Windows executable. The compatibility route is:

`PES2017.exe → Hangover-Wine WoW64 → FEX i386 backend → DXVK D3D9 → Vulkan/Turnip → Android GPU`

The Android APK does not bundle Wine, FEX, DXVK, or the game. It installs the runtime in the user's Termux environment and uses Termux:X11 as the display server. Termux and the separate Termux:X11 Android APK are required.

See [Termux runtime setup and limitations](docs/TERMUX-RUNTIME.md) before using v0.5.0. The requested no-Termux target is tracked separately in [Standalone Android runtime roadmap](docs/STANDALONE-ANDROID-ROADMAP.md). v0.5.0 is not standalone.

## Settings that are active
- **FPS limit:** passed to DXVK as `d3d9.maxFrameRate` when the launch script starts.
- **Graphics profile, render resolution, render scale:** saved and exported, but not yet consumed by the runtime. They do not currently change the game's internal rendering settings.

## Current verification boundary
The Android launcher build and shell-script syntax are checked in CI. The runtime scripts pin and verify DXVK downloads by SHA-256. These checks do **not** constitute a successful PES 2017 boot.

No reproducible in-game boot has yet been verified on the target Android device. DXVK needs a Vulkan 1.3 driver with required features, and actual compatibility with the user's D3D9, D3DX9, input, audio, CRT, Steam-related and game-specific code paths still needs on-device testing. Steam/copy protection is not bypassed.

## Build
Open the `android/` directory in Android Studio, or run the GitHub Actions workflow. The workflow builds an `arm64-v8a` debug APK and validates the Termux scripts with `bash -n`.

## Legal and distribution boundary
This repository does not distribute PES 2017 executables, game assets, cracks, Steam DLLs, or proprietary runtime binaries. Use only game files you are legally entitled to use.

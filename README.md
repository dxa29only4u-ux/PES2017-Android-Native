# PES 2017 Android Launcher

Experimental ARM64 Android launcher and compatibility-runtime research project for a legally obtained PES 2017 Windows installation.

> **Current build:** launcher UI milestone (v0.2.0). It can persist a selected game folder, scan for `PES2017.exe` and CPK archives, and save graphics/FPS preferences. It **cannot launch the Windows game yet** because the x86 execution and Win32 compatibility runtime is not integrated.

## Launcher features
- Android Storage Access Framework folder picker with persisted read access.
- Recursive folder scan for `PES2017.exe`, `dt00_win.cpk`, `dt10_win.cpk`, and other CPK archives.
- Saved graphics profile, render resolution, render scale, and FPS limit preferences.
- Launcher readiness message that explains the missing runtime instead of pretending the game has started.
- ARM64 JNI shell and native PE metadata inspection module retained for development.

## Runtime status
PES 2017's executable inspected for this project is a 32-bit x86 Windows PE. The Android app is ARM64. A playable port still requires an x86 CPU translation/execution layer, a Win32/CRT loader and API implementation, process/thread/memory/exception handling, and the game's graphics/audio/input integration. The PES 2013 Moderno APK is a useful reference for a bundled PC32/QEMU-derived compatibility approach, but its runtime has not been integrated and compatibility with PES 2017 is unproven.

The graphics settings in this milestone are stored preferences only. They do not affect game rendering until the runtime consumes them.

## Build
Open the `android/` directory in Android Studio, or run the GitHub Actions workflow. The workflow builds an `arm64-v8a` debug APK.

## Legal and distribution boundary
This repository does not distribute PES 2017 executables, game assets, cracks, or proprietary third-party runtime binaries. Select only game files you are legally entitled to use.

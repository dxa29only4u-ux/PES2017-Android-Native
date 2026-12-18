# PES 2017 Android Launcher

Experimental ARM64 Android launcher and compatibility-runtime research project for a legally obtained PES 2017 Windows installation.

> **Current build:** launcher utility v0.3.0. It stores a selected game folder, validates the PES executable as PE32/x86, checks the CPK signatures for `dt00_win.cpk` and `dt10_win.cpk`, saves graphics/FPS preferences, and exports `pes2017_launcher.ini` to the game folder. It **cannot launch the Windows game yet** because the x86 execution and Win32 compatibility runtime is not integrated.

## Launcher features
- Android Storage Access Framework folder picker with persisted read/write grants where the folder provider supports them.
- Recursive scan for `PES2017.exe` and CPK archives.
- Header validation: MZ + PE signature, x86 machine type, PE32 optional-header magic, and CPK signature.
- Saved graphics profile, render resolution, render scale, and FPS limit preferences.
- Export of `pes2017_launcher.ini` into the selected game folder.
- Explicit launch gate that explains the missing runtime instead of pretending the game has started.
- ARM64 JNI shell and native PE metadata inspection module retained for development.

## What the settings do today
Graphics options are saved as preferences and exported to `pes2017_launcher.ini`. They are not yet consumed by a game runtime and therefore do not change in-game rendering in this version. The generated file is an integration interface for a future runtime, not evidence that the options already work in-game.

## Runtime status
The inspected PES 2017 executable is a 32-bit x86 Windows PE, while this app is an ARM64 Android process. A playable port still requires an x86 execution/translation layer, a Win32/CRT loader and API implementation, process/thread/memory/exception handling, and graphics/audio/input integration. Box64's standard execution path targets x86-64; its Box32 support is still experimental. Simply packaging Box64 does not provide a proven PES 2017 x86 runtime.

The PES 2013 Moderno APK is a useful technical reference for a bundled PC32/QEMU-derived compatibility approach, but its runtime has not been integrated into this project, and compatibility with PES 2017 is unproven.

## Build
Open the `android/` directory in Android Studio, or run the GitHub Actions workflow. The workflow builds an `arm64-v8a` debug APK.

## Legal and distribution boundary
This repository does not distribute PES 2017 executables, game assets, cracks, or proprietary third-party runtime binaries. Select only game files you are legally entitled to use.

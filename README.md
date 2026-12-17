# PES2017 Android Native

Experimental research project for analyzing a legally obtained PES 2017 Windows executable and developing an ARM64 Android-native port.

> **Status:** scaffolding only. No proprietary game executable, game assets, or copyrighted game code is included.

## Current scope
- PE32/PE32+ executable inspection (headers, sections, import table).
- Native Android ARM64 application shell using Android NDK and JNI.
- CMake-based native build and GitHub Actions APK build.
- Documentation for the future x86-to-AArch64 recompilation and Win32 compatibility work.

## Important limitations
This repository is not yet a playable port. A PE analyzer does not translate a game automatically. Actual game-specific recompilation requires a legally obtained, exact PES2017 executable and substantial implementation of CPU instruction translation, Windows APIs, graphics, audio, input, threading, and loader behavior.

The project does not distribute PES 2017 binaries, game assets, cracks, or third-party proprietary files.

## Build
Open the `android/` directory in Android Studio, or use the GitHub Actions workflow to build a debug APK.

## Layout
- `tools/pe-analyzer/` — standalone Python PE inspection utility.
- `android/app/src/main/cpp/` — native ARM64/JNI foundation.
- `docs/` — architecture, analysis workflow, and milestones.
- `.github/workflows/` — CI build.

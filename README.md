# PES2017 Android Native

Experimental research project for analyzing a legally obtained PES 2017 Windows executable and developing an ARM64 Android-native port.

> **Status:** native framework and PE inspection utility. This is not yet a playable port. No proprietary game executable, game assets, or copyrighted game code is included.

## Current scope
- Standalone Python PE32/PE32+ inspection tool.
- Portable C++ PE metadata parser integrated with the Android NDK library.
- Android document picker to inspect a user-selected PE file without executing it.
- Header, section, ordinary import module, import-by-name, and ordinal-import reporting.
- Native Android ARM64 application shell using JNI.
- GitHub Actions tests for the Python analyzer and C++ parser, followed by an Android debug APK build.

## Important limitations
The PE parser is an inspection component, not a Windows loader. It does not map executable sections, apply relocations, resolve imported functions, process delay imports, execute x86 instructions, or start PES 2017. Actual native porting requires the exact executable and substantial implementation of CPU translation, the Windows/CRT ABI, graphics, audio, input, threading, memory, and exception behavior.

The project does not distribute PES 2017 binaries, game assets, cracks, or third-party proprietary files. Use only an executable you are legally entitled to inspect.

## Build
Open the android/ directory in Android Studio, or use the GitHub Actions workflow to build the arm64-v8a debug APK.

## Layout
- tools/pe-analyzer/ — standalone Python PE inspection utility.
- android/app/src/main/cpp/ — portable C++ PE metadata parser and JNI bridge.
- tests/ — Python analyzer unit tests.
- docs/ — architecture, PE parser boundaries, and milestones.
- .github/workflows/ — host-side tests and Android APK build.

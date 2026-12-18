# Milestones

- [x] Initialize repository and Android ARM64/JNI skeleton.
- [x] Add Python PE header/section/import inspection utility.
- [x] Add portable C++ PE32/PE32+ header and section parser.
- [x] Parse ordinary import modules, imported names, and ordinal imports.
- [x] Add launcher UI with persistent game-folder access and recursive EXE/CPK discovery.
- [x] Validate PES2017.exe MZ/PE signature, PE32 optional header, and x86 machine type.
- [x] Validate dt00_win.cpk and dt10_win.cpk CPK signatures.
- [x] Add saved graphics profile, render-resolution, render-scale, and FPS preferences.
- [x] Export launcher preferences to pes2017_launcher.ini in the selected game folder.
- [x] Add a launch gate that reports the missing Windows x86 runtime instead of invoking a non-existent runner.
- [x] Add Python/C++ tests and Android debug APK CI.
- [ ] Connect saved launcher preferences to a real renderer/runtime.
- [ ] Integrate and validate an ARM64-hosted x86 execution layer for 32-bit Windows applications.
- [ ] Implement the required Win32/CRT loader, APIs, memory, threading, TLS, and exception behavior.
- [ ] Establish graphics/audio/input compatibility for the exact PES 2017 executable.
- [ ] Reach first reproducible game boot, then profile and optimize.

A successful launcher APK build validates the Android shell, file checks, and preferences only. It does not indicate that PES 2017 itself is running.

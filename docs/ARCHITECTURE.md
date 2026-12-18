# Architecture and technical boundaries

## Target executable
The inspected PES 2017 executable is PE32/x86 (Windows GUI). Its imports include D3D9/D3DX9, DirectInput/XInput, DirectSound/WinMM, MSVC 2010 runtime, and Steam-related APIs. The Android host process is ARM64.

## Current execution route
The launcher uses a Termux-hosted compatibility runtime rather than claiming the game has been statically ported to ARM64:

1. **Android launcher** — validates the EXE and CPK headers, saves graphics/FPS preferences, and requests the Termux runtime or launch script using the official RUN_COMMAND service.
2. **Termux environment** — installs Hangover-Wine 11.16 and its emulator components, including the FEX i386 backend.
3. **x86-32 execution** — Hangover uses WoW64 and `HODLL=libwow64fex.dll` to emulate the 32-bit Windows application on ARM64.
4. **Graphics** — DXVK D3D9 is installed with x32 DLL in `syswow64` and AArch64 DLL in `system32`; DXVK translates D3D9 to Vulkan.
5. **Display/audio** — Termux:X11 provides the X server; PulseAudio is started for the Wine session; input compatibility remains to be verified.
6. **Game data** — the game remains in the user's selected internal shared-storage folder. The launcher never repacks or modifies EXE/CPK files.

## Implemented in repository
- Python and C++ PE metadata inspection.
- Android ARM64 launcher UI and persistent primary shared-storage folder selection.
- Recursive EXE/CPK scan; checks MZ/PE signature, x86 machine, PE32 optional header and CPK signature.
- Saved graphics profile, render resolution, render scale and FPS cap.
- Config export to `pes2017_launcher.ini`.
- Termux RUN_COMMAND integration with a dedicated permission, package visibility declarations, and a one-shot PendingIntent result receiver that stores command exit status.
- Runtime setup script pins DXVK 3.1.1 assets, verifies SHA-256 and PE machine types, records installed DLL hashes, and enforces a Vulkan 1.3 preflight.
- Launch script validates path, CPK headers, runtime DLL file hashes and a Vulkan 1.3 version string before starting Hangover-Wine. DXVK config/log/cache paths stay under Termux's runtime directory.

## Active vs saved settings
- FPS cap is passed to DXVK through `d3d9.maxFrameRate`.
- Graphics profile, render resolution and render scale are currently only stored/exported. No verified runtime mapping applies them to PES 2017 yet.

## Not yet proven
- A successful PES 2017 boot on the target Android device.
- Vulkan extension/feature compatibility and stable DXVK device creation on the target driver.
- Full D3DX9, MSVC 2010 CRT, DInput/XInput, DirectSound/WinMM, threading, TLS, memory and exception behavior.
- Steam-related startup behavior and any copy-protection requirements. DRM is not bypassed.
- Controller mapping, audio behavior, frame pacing, resolution scaling and in-game stability.

A passing CI build only proves that the Android launcher and script syntax compile. A playable status requires a reproducible boot and in-game test on the target device.

## References
- [Hangover](https://github.com/AndreRH/hangover)
- [Termux RUN_COMMAND API](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent)
- [Termux:X11](https://github.com/termux/termux-x11)
- [DXVK configuration](https://github.com/doitsujin/dxvk/blob/master/dxvk.conf)

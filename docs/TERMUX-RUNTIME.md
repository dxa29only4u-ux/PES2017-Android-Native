# Hangover runtime on Termux

This project uses a compatibility runtime, not a static recompilation of PES 2017 into ARM64 game code.

## Components

- Hangover-Wine for the ARM64 Wine/WoW64 environment.
- Hangover's `libwow64fex.dll` backend for the 32-bit x86 Windows executable.
- DXVK D3D9: x32 `d3d9.dll` in the WoW64 `syswow64` directory and AArch64 `d3d9.dll` in `system32`.
- Termux:X11 as the Android display surface.
- Turnip/Freedreno Vulkan driver and Vulkan tools.

Hangover documents `HODLL=libwow64fex.dll` for i386 emulation and the DXVK DLL placement. It also warns that DXVK needs a Vulkan 1.3 driver with specific features; a version check alone does not prove the driver is fully compatible:
- https://github.com/AndreRH/hangover
- https://github.com/doitsujin/dxvk

The installer downloads pinned DXVK 3.1.1 assets, verifies SHA-256 and the PE machine type of each DLL before extracting either DLL, and stops unless `vulkaninfo` reports Vulkan 1.3 or newer. It records hashes for the installed DLLs, which the launch script checks again. The launcher receives the Termux command's exit code and stores its last result. It does not download or bundle any PES executable, CPK archive, Steam DLL, crack, or third-party game file.

## Prerequisites

1. Install the official Termux app from GitHub or F-Droid. Use the same signing source for related Termux add-ons.
2. Install the Termux:X11 Android APK `termux-x11-default-release.apk` from the official nightly release:
   https://github.com/termux/termux-x11/releases/tag/nightly
3. Open Termux once and allow its storage permission. The installer also runs `termux-setup-storage`.
4. In Termux, edit `~/.termux/termux.properties` and add:
   ```properties
allow-external-apps=true
```
   Restart Termux after changing the property.
5. Open Android App Info for **PES 2017 Launcher** → Permissions → Additional permissions and grant **Run commands in Termux environment**. The launcher declares `com.termux.permission.RUN_COMMAND`.
6. If Android blocks the foreground Termux session, allow Termux's **Display over other apps** permission. This is optional on some Android versions/devices.
7. Put the game folder under internal shared storage (primary volume), for example `/storage/emulated/0/Download/PES2017`. The launcher deliberately rejects cloud-provider folders, external SD-card URIs, and paths it cannot safely translate into a Termux filesystem path.

The Termux integration uses the documented `RunCommandService` API and passes the script over stdin. Runtime installation uses session action `0` so the user can see package output in Termux; game launch uses session action `2` so the Termux terminal activity does not cover Termux:X11. The API requires `com.termux.permission.RUN_COMMAND` plus `allow-external-apps=true`. Passing a script through stdin requires Termux 0.109 or newer:
https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent

## Install runtime from the launcher

1. Open **PES 2017 Launcher**.
2. Tap **INSTALL / UPDATE HANGOVER RUNTIME** and accept the Android RUN_COMMAND permission.
3. The Termux session installs the Termux X11 repository package, Hangover-Wine and its emulator backends, the Termux:X11 companion package, Turnip/Vulkan tools, and DXVK 3.1.1 x32 + AArch64 DLLs.
4. Watch the Termux session to completion. If `pkg` reports an unavailable package, a repository error, a failed hash check, or Wine version check fails, stop there and do not try to launch the game.
5. Open the Termux:X11 Android app at least once if it does not open automatically.

The Android Termux:X11 APK and its Termux companion package are distinct. The installer installs only the companion package; the APK is installed manually from the official nightly release. Official setup instructions:
https://github.com/termux/termux-x11#setup-instructions

## Launch

1. In the launcher, select the game folder on internal shared storage.
2. Wait until the panel reports valid `PES2017.exe` PE32/x86 and valid `dt00_win.cpk` / `dt10_win.cpk` signatures.
3. Select the desired FPS cap and tap **JALANKAN PES 2017**.
4. The launch script verifies the game path, core CPK signatures, installed runtime files, and a Vulkan 1.3 version string before starting Hangover-Wine with FEX and DXVK D3D9.

The launch script writes `d3d9.maxFrameRate` to a private config under `~/.local/share/pes2017-runtime/dxvk-3.1.1/dxvk.conf` and passes it with `DXVK_CONFIG_FILE`; it does not create or overwrite `dxvk.conf` in the game folder. A positive integer caps the frame rate. The graphics profile, render resolution, and render scale remain saved preferences and are not yet translated into in-game settings:
https://github.com/doitsujin/dxvk/blob/master/dxvk.conf

## Known unverified areas

- No successful PES 2017 game boot has yet been demonstrated on the target Android device.
- `vulkaninfo` reporting Vulkan 1.3 is only a preflight check; required extensions/features, driver stability, and DXVK device creation still need a real game test.
- PES 2017 imports D3D9, D3DX9, DirectInput/XInput, DirectSound/WinMM, MSVC 2010 runtime, and Steam-related APIs. Not every imported API or game-specific dependency is proven to work in this runtime.
- The game may still fail on startup, at a video, during shader compilation, when reading game data, or due to Steam/copy-protection requirements. This project does not bypass copy protection or DRM.
- The first Wine prefix creation takes additional time and storage.
- Cloud-backed folders, external SD-card paths, and non-primary storage volumes are not supported by this bridge.
- Render resolution and render scale are not applied yet.

A successful Android APK build validates the launcher and its bridge. It does not prove that PES 2017 is playable. A playable claim requires a reproducible game boot and in-game test on the target device.

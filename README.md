# PES 2017 Android Launcher

Two separate build targets are maintained:

- **Legacy v0.5.0:** small PE32/CPK validator and Termux/Hangover/FEX/DXVK bridge. It requires Termux and Termux:X11; it is not standalone.
- **Standalone ARM64 experiment:** a Winlator-derived Android application that packages its runtime assets and uses an in-app Android X server. It is built by the separate workflow and does not require Termux.

## Standalone build

The standalone workflow checks out a pinned Winlator Android source revision, applies a PES 2017-specific launcher screen, and builds an ARM64 APK. The APK includes Wine/Box64 root filesystem and graphics/runtime assets; the PES 2017 EXE and CPK files remain on the user's storage.

See [standalone build notes](standalone/README.md) for architecture and limitations.

**Important:** PES2017.exe is PE32/x86. The Winlator base app's documented user-facing support is x86-64. A successful APK build does not prove that the 32-bit WOW64 CPU backend works or that PES 2017 boots. Actual target-device testing is still mandatory before calling this a playable port.

## Existing legacy build

The original [Android ARM64 CI](.github/workflows/android.yml) workflow and Termux prototype remain available for comparison. Existing PE analyzer and CPK inspection work is retained.

## Legal

This repository does not distribute PES 2017 executables, CPK files, game assets, cracks, Steam DLLs or proprietary runtime binaries. The standalone app is derived from Winlator app source under LGPL-2.1; see the third-party notices included in its APK. Each bundled runtime component retains its own license.

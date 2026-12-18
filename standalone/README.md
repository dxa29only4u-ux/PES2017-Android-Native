# PES 2017 Standalone Android build

This build is a separate experimental target from the legacy v0.5.0 Termux prototype.

## Engine base

The build workflow checks out Winlator Android app source at commit
`dce5d3f6486ad36981ec0d74e780f99e5a0a4530` (LGPL-2.1), applies the small
PES-specific launcher shell, and builds an ARM64 APK. The source already includes
an Android-managed root filesystem, Wine/Box64 runtime integration, DXVK packages,
audio services, input controls and an in-app X server. The APK therefore contains
runtime assets and is expected to be much larger than the 1 MB PE-inspector app.

The game executable and CPK files are not packaged. The user selects a game folder
through Android's Storage Access Framework. The launcher checks the PE32/x86
header and the CPK signatures before creating a Wine container and starting
`PES2017.exe` through Winlator's Android display/runtime path.

## Critical compatibility limitation

PES 2017 is a 32-bit x86 Windows application. The pinned Winlator app documents
its user-facing support as x86-64 Windows applications. Its ARM64 Wine/Box64
runtime is a viable Android foundation, but this build does **not** yet prove that
the required WOW64 x86-32 CPU backend is available and correctly registered.
An APK build passing CI only proves that the standalone Android shell and engine
compile. It does not prove that PES 2017 reaches the menu or runs a match.

Do not distribute the APK as a playable PES 2017 port until testing on the target
phone confirms: Wine WoW64 x86 execution, D3D9/DXVK device creation, audio/input,
CPK access, main menu, match loading and stability.

## Build

Run GitHub Actions workflow **PES 2017 Standalone Android ARM64**. The artifact
name is `PES2017-Standalone-ARM64-experimental`.

The existing `Android ARM64 CI` workflow and v0.5.0 Termux APK remain unchanged.

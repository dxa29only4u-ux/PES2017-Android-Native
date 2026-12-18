# Standalone Android runtime roadmap

## Goal

Run the user's legally obtained PES 2017 PC installation from one Android APK, without requiring Termux or Termux:X11. The game remains a Windows PE32/x86 executable; this is a compatibility-layer port, not a native ARM64 recompilation of Konami game code.

## Findings that affect the design

1. FEX-Emu's own FAQ says the full Linux FEX environment does not target Android. Android syscall filtering, filesystem differences, and GPU-device access are material blockers. FEXCore may be built for Android, but the library alone is not a complete executable runtime.
   - https://wiki.fex-emu.com/index.php/FAQ
2. Hangover is an ARM64 Wine compatibility project that uses emulator DLLs and WoW64 to run x86/x86-64 Windows applications. The current Termux package route depends on a Linux-like userspace and does not automatically become a self-contained Android runtime when copied into an APK.
   - https://github.com/AndreRH/hangover
3. Winlator demonstrates a practical Android application architecture around Wine, Box86/Box64, Mesa/Turnip, and DXVK. Its Android app source is available under LGPL-2.1. It is a reference/fork candidate, not proof that this specific 32-bit PES 2017 build will work.
   - https://github.com/brunodev85/winlator-app
   - https://github.com/brunodev85/winlator

## Architecture decision

Do not bundle the existing Termux Hangover/FEX package blindly. Evaluate an Android-native Wine compatibility stack first, using Winlator's Android lifecycle, environment management, graphics-surface, and runtime-install patterns as the reference.

The target stack must provide all of the following inside the application-managed sandbox:

- ARM64 Android host integration and native process/runtime loading.
- A verified x86 32-bit Windows execution path for PE32 games. Confirm whether the selected Wine build uses WoW64 plus Box86/Box64 or another supported 32-bit backend; do not assume an x86-64-only Box64 build is sufficient.
- Wine prefix/root filesystem setup and required Win32 components.
- D3D9-to-Vulkan translation. Start with a DXVK version compatible with the selected Wine and Android Vulkan stack; do not carry over the current DXVK 3.1.1 Vulkan 1.3 requirement without validating the replacement stack.
- An Android-native display/surface path. Termux:X11 and external X server dependencies must be removed for a truly single-app experience.
- Audio and input integration, including keyboard/gamepad and DirectInput/XInput compatibility.
- Runtime extraction/update into app-private storage with integrity checks, resumable downloads, free-space checks, and clear failure reporting.

## Implementation phases

### Phase A — runtime feasibility (current)

- [x] Inspect current launcher and identify Termux-specific coupling.
- [x] Confirm FEX full Linux environment is not an Android-native drop-in.
- [x] Identify Winlator Android source as a reference implementation and check its published license.
- [ ] Inspect the reference runtime's exact 32-bit x86 execution path and required native components.
- [ ] Verify licensing and redistribution terms for every runtime component independently.
- [ ] Produce a minimal architecture proof: start an ARM64 native runtime process and render a test surface without Termux.

### Phase B — Android runtime foundation

- [ ] Add an internal runtime manager and versioned app-private runtime directory.
- [ ] Integrate a verified Android-compatible Wine + x86-32 backend.
- [ ] Add first-run runtime provisioning with SHA-256 verification and rollback on failure.
- [ ] Integrate native Android display and input; remove Termux RUN_COMMAND and Termux:X11.
- [ ] Add runtime diagnostics for CPU backend, Wine version, Vulkan device/extensions, and surface creation.

### Phase C — PES 2017 compatibility

- [ ] Validate PE32/x86 execution with a small legal test executable.
- [ ] Validate D3D9 device creation and DXVK shader/cache paths.
- [ ] Validate D3DX9, MSVC 2010 runtime, DirectInput/XInput, DirectSound/WinMM, TLS, and memory behavior.
- [ ] Launch the user's PES 2017 executable and confirm main-menu boot.
- [ ] Test CPK reads, video playback, match loading, controls, audio, and stability.

### Phase D — standalone release

- [ ] Remove Termux-specific permissions, package queries, receivers, and scripts.
- [ ] Add runtime update/uninstall/storage controls.
- [ ] Wire render-scale/resolution settings only through verified runtime mechanisms.
- [ ] Build and install the standalone APK on the target device.
- [ ] Publish only after reproducible on-device game testing.

## Current status and non-goals

- v0.5.0 remains the existing Termux-based prototype and is not the standalone build.
- A successful Gradle/CI build proves only that the Android app compiles; it does not prove that Wine starts or that PES 2017 is playable.
- Do not copy proprietary binaries from third-party game-port APKs. Use source projects and comply with each component's license.
- Do not distribute PES 2017 EXE/CPK files, proprietary game assets, Steam DLLs, cracks, or DRM bypasses.

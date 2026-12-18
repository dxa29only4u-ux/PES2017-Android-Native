# Milestones

- [x] Initialize repository and Android ARM64/JNI skeleton.
- [x] Add Python PE header/section/import inspection utility.
- [x] Add portable C++ PE32/PE32+ metadata parser and tests.
- [x] Add launcher UI with persisted game-folder access.
- [x] Validate PES2017.exe MZ/PE signature, PE32 optional header and x86 machine type.
- [x] Validate dt00_win.cpk and dt10_win.cpk CPK signatures.
- [x] Save graphics profile, render-resolution, render-scale and FPS preferences.
- [x] Export preferences to pes2017_launcher.ini.
- [x] Add Termux RUN_COMMAND bridge, manifest permission declarations, and returned command exit status.
- [x] Add Hangover-Wine/FEX i386 + DXVK D3D9 runtime installer script.
- [x] Add launch script with path, CPK and Vulkan preflight checks.
- [x] Add CI syntax checks for runtime scripts.
- [ ] Confirm a clean Hangover runtime installation on the target phone.
- [ ] Confirm Vulkan 1.3 feature support and DXVK D3D9 device creation on the target phone.
- [ ] Boot the exact PES 2017 executable to the main menu on-device.
- [ ] Validate game input, audio, CPK/data access, and session stability.
- [ ] Apply render-resolution/render-scale settings through an actual runtime mechanism.
- [ ] Benchmark frame pacing and tune FPS cap after reproducible gameplay tests.

The current code provides a real runtime launch route, but does not claim that the game has booted. APK/CI success and runtime-script syntax checks are not proof of playability.

## Standalone Android target

- [x] Identify that v0.5.0 is Termux-dependent and cannot be made standalone by copying its FEX packages.
- [x] Record FEX-Emu Android limitations and Winlator as an Android architecture reference.
- [ ] Verify a working Android-native PE32/x86 execution backend; current Winlator reference documentation primarily describes x86_64 and does not yet prove PES 2017 compatibility.
- [ ] Integrate runtime provisioning, Android display surface, audio, and input without Termux.
- [ ] Prove D3D9/DXVK startup, then boot PES 2017 to the main menu on the target phone.

See [STANDALONE-ANDROID-ROADMAP.md](STANDALONE-ANDROID-ROADMAP.md). The standalone target is not implemented yet; v0.5.0 remains the Termux prototype.

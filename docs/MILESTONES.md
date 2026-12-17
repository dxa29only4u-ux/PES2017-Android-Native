# Milestones

- [x] Initialize repository and Android ARM64/JNI skeleton.
- [x] Add initial PE header/section/import inspection utility.
- [x] Add CI workflow for Android debug APK.
- [ ] Validate analyzer against a known, legally distributable PE test fixture.
- [ ] Inspect the user's legally obtained PES 2017 executable and record its exact build identity.
- [ ] Build an instruction inventory and control-flow analysis.
- [ ] Define a tested x86 instruction subset and AArch64 translation semantics.
- [ ] Implement runtime components based on observed imports and behavior.
- [ ] Establish graphics/audio/input compatibility.
- [ ] Reach first reproducible game boot, then profile and optimize.

A successful Android APK build only validates the shell and toolchain. It does not indicate that PES 2017 itself is running.

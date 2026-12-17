# Milestones

- [x] Initialize repository and Android ARM64/JNI skeleton.
- [x] Add Python PE header/section/import inspection utility.
- [x] Add portable C++ PE32/PE32+ header and section parser.
- [x] Parse ordinary import modules, imported names, and ordinal imports.
- [x] Add Android file picker and JNI report path for user-selected PE files.
- [x] Add Python/C++ tests and Android debug APK CI.
- [ ] Extend parser for relocation blocks, delay imports, and export tables.
- [ ] Validate analyzer against a known, legally distributable PE test fixture.
- [ ] Inspect the user's legally obtained PES 2017 executable and record its exact build identity.
- [ ] Build an instruction inventory and control-flow analysis.
- [ ] Define a tested x86 instruction subset and AArch64 translation semantics.
- [ ] Implement runtime components based on observed imports and behavior.
- [ ] Establish graphics/audio/input compatibility.
- [ ] Reach first reproducible game boot, then profile and optimize.

A successful Android APK build validates the shell and inspection utility only. It does not indicate that PES 2017 itself is running.

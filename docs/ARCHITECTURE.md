# Architecture and technical boundaries

## Intended execution model
The target is an Android ARM64 process containing translated game code and native compatibility subsystems. This is not a Windows emulator or a Wine/Box64 wrapper.

## Current implementation
1. **PE inspection** — Python and portable C++ code inspect PE32/PE32+ headers, section metadata, and ordinary import descriptors/thunks. The Android shell can select a PE file through the Storage Access Framework and display this report. The selected file is never executed.
2. **x86 analysis and lifting** — not implemented. It requires the exact target executable to identify instruction coverage, control flow, x87/SSE use, and indirect control flow.
3. **Runtime/ABI** — not implemented. The subset of Win32, CRT, memory, exception, TLS, synchronization, and loader behavior must be derived from observed imports and runtime behavior.
4. **Graphics** — not selected. Determine the actual graphics API from imports and runtime traces; do not assume D3D9/D3D11.
5. **Audio/input/filesystem** — not implemented. Determine required APIs and data access patterns from the target build.
6. **Android integration** — NDK/JNI ARM64 shell and PE inspection UI are present. This does not yet host translated game code.

## Key engineering risks
- x86 instruction coverage, x87/SSE semantics, self-modifying code, indirect branches, and exception unwinding.
- Win32 callbacks, COM interfaces, thread scheduling, TLS, and synchronization semantics.
- GPU API compatibility, shader translation, resource formats, and frame pacing.
- Exact executable version and dependencies materially affect the implementation.

## Rule
Every game-specific conclusion must be backed by inspection of the user's own executable or reproducible runtime evidence. The current repository contains general-purpose scaffolding and a PE inspection utility only.

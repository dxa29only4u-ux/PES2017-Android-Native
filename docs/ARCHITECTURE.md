# Architecture and technical boundaries

## Intended execution model
The target is an Android ARM64 process containing translated game code and native compatibility subsystems. This is not a Windows emulator or a Wine/Box64 wrapper.

## Planned layers
1. **PE inspection** — identify the exact executable format, machine type, sections, imports, relocations, and entry point.
2. **x86 analysis and lifting** — decode instructions, recover control flow, model flags/registers, and translate supported blocks to AArch64. Unsupported instructions must be detected, not silently skipped.
3. **Runtime/ABI** — implement the subset of Win32, CRT, memory management, exceptions, TLS, synchronization, and loader behavior actually used by the executable.
4. **Graphics** — determine the real graphics API from imports and runtime traces before selecting a backend. Do not assume D3D9/D3D11 until verified.
5. **Audio/input/filesystem** — implement the APIs and data access patterns used by the target build.
6. **Android integration** — NDK, JNI, lifecycle, storage permissions, input mapping, and ARM64 packaging.

## Key engineering risks
- x86 instruction coverage, x87/SSE semantics, self-modifying code, indirect branches, and exception unwinding.
- Win32 callbacks, COM interfaces, thread scheduling, TLS, and synchronization semantics.
- GPU API compatibility, shader translation, resource formats, and frame pacing.
- Exact executable version and dependencies materially affect the implementation.

## Rule
Every game-specific conclusion must be backed by inspection of the user's own executable or reproducible runtime evidence. The current repository contains only generic scaffolding.

# PES2017.exe — static PE inspection report

## Sample identity
- Supplied filename: `PES2017.exe`
- Size: 110,180,352 bytes (about 105.1 MiB)
- SHA-256: `2e1b4df2b94e05276598c4f7b5d9c5594537b185f0bac5562d46fb93daacdf7e`
- PE signature: valid `PE\0\0`
- COFF timestamp field: `0x57C91923` (2016-09-02 06:16:03 UTC; header metadata, not proof of exact release date)

## Architecture and image layout
- Machine: `0x014C` — Intel x86 / 32-bit.
- Optional header: PE32 (`0x010B`), not PE32+.
- Subsystem: Windows GUI (`2`).
- Preferred image base: `0x00400000`.
- Entry-point RVA: `0x043D6000`; VA: `0x047D6000`.
- Entry point lies in the small `.link` section (34-byte virtual size). Its initial bytes contain a short x86 function with several relative calls; this is not the full game entry logic.
- Image size: `0x0691C000` (about 105.1 MiB).
- Section alignment: `0x1000`; file alignment: `0x200`.
- 14 sections: `.srdata`, `.sdata`, `.xtls`, `.code`, `.text`, `.idata`, `.trace`, `.xcode`, `.data1`, `.reloc`, `.link`, `.xtext`, `.data`, `.edata`.
- No overlay was detected: the last section's raw data ends at the end of the file.

## Loader-relevant findings
- Base-relocation data-directory entry is zero-sized/absent. A `.reloc` section name exists, but the PE loader directory does not advertise relocation records. The image also does not set the PE `DYNAMIC_BASE` characteristic. Treat the preferred base as significant; do not assume the executable can be safely rebased.
- TLS directory is present (RVA `0x043D4008`, size 24) and declares a TLS callback at VA `0x047D40A0`. A native loader/recompiler will need to account for TLS initialization and callback invocation semantics.
- Export directory is present. It identifies the module name as `MIXED.EXE`, with 41 export address entries and 31 named exports. Named exports include TinyXML/TiXmlString and C++ standard-library symbols. This is not evidence that the file is a managed .NET assembly.
- CLR/.NET data-directory entry is absent. The file is a native PE image.
- Import directory is present; delay-import directory is absent.
- Security/certificate directory is absent.

## Imported Windows modules
The ordinary import table contains 25 DLL modules:

| Module | Imported symbols |
|---|---:|
| advapi32.dll | 10 |
| d3d9.dll | 5 |
| d3dx9_43.dll | 1 |
| dinput8.dll | 1 |
| dsound.dll | 3 |
| gdi32.dll | 8 |
| imm32.dll | 1 |
| iphlpapi.dll | 10 |
| kernel32.dll | 155 |
| msvcp100.dll | 99 |
| msvcr100.dll | 212 |
| ole32.dll | 4 |
| oleaut32.dll | 3 |
| psapi.dll | 1 |
| secur32.dll | 1 |
| shell32.dll | 5 |
| shlwapi.dll | 1 |
| steam_api.dll | 12 |
| user32.dll | 73 |
| winhttp.dll | 15 |
| wininet.dll | 8 |
| winmm.dll | 4 |
| wlanapi.dll | 4 |
| ws2_32.dll | 43 |
| xinput1_3.dll | 3 |

### API implications
- **Graphics:** `d3d9.dll!Direct3DCreate9` and `d3dx9_43.dll!D3DXSaveTextureToFileA` are imported. This is direct evidence of a Direct3D 9 dependency. Strings mentioning D3D10/D3D11 were also found, but those APIs are not in the ordinary import table; they may belong to embedded components or optional/dynamically loaded paths. Do not select a D3D11 backend based on strings alone.
- **Input:** DirectInput 8 and XInput 1.3 are imported.
- **Audio/timing:** DirectSound and WinMM timing APIs are imported.
- **Runtime:** MSVC 2010-era runtime DLL names `msvcr100.dll` and `msvcp100.dll` are imported. The C++ exception handler symbol `__CxxFrameHandler3` is present.
- **Platform services:** Win32 windowing, file, memory, thread, synchronization, registry, networking, WLAN, HTTP/WinINet, COM/OLE, and Steamworks APIs are imported.

## Embedded strings and identity clues
- Strings include `Pro Evolution Soccer 2017 Boot`, `Pro Evolution Soccer 2017`, `PES2017`, `SOFTWARE\\KONAMI\\PES2017`, and PES 2017 content paths.
- Some stale/legacy PES 2016 strings also exist. They are not sufficient to identify the executable as PES 2016; the PES 2017 identifiers and paths are also present.
- A PDB-like path string references a KONAMI build directory and `MIXED.pdb`; the embedded path is build metadata, not a usable symbol file.

## Packing / protection observations
Several section names are nonstandard. The `.trace` section is executable and writable, while `.data` and `.edata` have very high measured byte entropy (approximately 8 bits/byte for `.data`, 7.9 for `.edata`). These are indicators of encoded, compressed, encrypted, or otherwise high-entropy content and warrant further unpacking/loader analysis. They do **not** identify a specific protector by themselves. No specific packer/protector is claimed at this stage.

## Porting consequences
1. The target is **32-bit x86**, so the Android target needs an x86-to-AArch64 translation/lifting layer. This is not a direct ARM64 rebuild from source.
2. D3D9 is the confirmed graphics dependency from the static import table. A native Android implementation will need a D3D9 compatibility/translation strategy, shader and resource-format coverage, and careful frame-pacing validation.
3. DirectInput/XInput, DirectSound, WinMM, Win32, MSVC runtime, COM, and Steamworks imports define initial compatibility surfaces. The import list is an inventory, not a complete API usage map.
4. TLS callbacks and the lack of advertised base relocations are important loader constraints.
5. The nonstandard/high-entropy sections mean ordinary static disassembly may not reveal all executable code. We need to determine whether code/data is unpacked or decrypted at runtime before committing to a translation strategy.

## What this report does not establish
- It does not prove the exact game build/version beyond embedded strings and PE metadata.
- It does not identify a specific packer/protector.
- It does not prove all imports are exercised at runtime.
- It does not reveal dynamically resolved APIs or fully unpacked code.
- It does not constitute a playable Android port.

## Next reverse-engineering steps
1. Analyze the TLS callback and entry-point call targets.
2. Identify whether high-entropy sections contain compressed/encrypted payloads or executable virtualized code.
3. Inspect the resource directory, load-config structure, and runtime API resolution paths.
4. Build an import/API compatibility inventory and identify required redistributable DLLs.
5. Obtain the matching game data and legally owned dependency DLLs for runtime behavior analysis.
6. Only then finalize the x86 translation boundary and D3D9-to-Android graphics architecture.

The executable itself is not copied into this repository; this report records its hash and static metadata only.


## Version resource and application manifest
The PE resource tree contains a Windows VERSIONINFO resource and an application manifest.
- CompanyName: `Konami Digital Entertainment Co., Ltd.`
- FileDescription / ProductName / Comments: `Pro Evolution Soccer 2017`
- InternalName / OriginalFilename: `pes2017.exe`
- FileVersion / ProductVersion: `1.0.0.0`
- LegalCopyright: `Copyright (C) 2016 Konami Digital Entertainment Co., Ltd.`
- Manifest declares `processorArchitecture="X86"`, `asInvoker`, and DPI awareness.
This strengthens the identification of the supplied sample as the PES 2017 PC executable; the generic version field `1.0.0.0` does not identify a particular patch/update revision.


## Entry-point bootstrap disassembly
GNU objdump disassembly of the entry-point stub at VA `0x047D6000` shows a 34-byte wrapper that calls:
- `0x047D5000` in `.reloc`
- `0x039105A0` in the high-entropy executable `.trace` section
- `0x047D4020` in `.data1`
- `0x038E6C30` in `.trace`

The first routine at `0x047D5000` pushes arguments matching the Win32 `VirtualAlloc` signature: size `0xFA00`, allocation type `0x3000` (MEM_RESERVE | MEM_COMMIT), and protection `0x40` (PAGE_EXECUTE_READWRITE), then calls the IAT slot identified as `kernel32.dll!VirtualAlloc`. It subsequently walks a table around VA `0x04696597` and writes pointers based on the allocated base plus per-entry offsets.

This is direct evidence of a runtime bootstrap that allocates executable memory and performs pointer fixups. Combined with the high-entropy executable `.trace` section and calls into it, it strongly suggests runtime code preparation/unpacking or a protected execution layer. It does not, by itself, identify a specific commercial protector or prove that all game code is packed.

#!/usr/bin/env python3
"""Small dependency-free PE header, section, and import-table inspector."""
import argparse
import struct
import sys
from pathlib import Path

MACHINES = {0x014C: "x86", 0x8664: "x86-64", 0x01C0: "ARM", 0x01C4: "ARMv7", 0xAA64: "ARM64"}
DIRECTORY_IMPORT = 1


class PEError(Exception):
    pass


def u16(data, off):
    return struct.unpack_from("<H", data, off)[0]


def u32(data, off):
    return struct.unpack_from("<I", data, off)[0]


def parse_pe(data):
    if len(data) < 0x40 or data[:2] != b"MZ":
        raise PEError("Missing DOS MZ header or file is too small")
    pe_off = u32(data, 0x3C)
    if pe_off + 24 > len(data) or data[pe_off:pe_off + 4] != b"PE\0\0":
        raise PEError("Invalid PE signature or truncated COFF header")

    coff = pe_off + 4
    machine = u16(data, coff)
    section_count = u16(data, coff + 2)
    optional_size = u16(data, coff + 16)
    optional = coff + 20
    if optional + optional_size > len(data) or optional_size < 2:
        raise PEError("Truncated optional header")

    magic = u16(data, optional)
    if magic == 0x10B:
        kind, directory_count_off, directories_off = "PE32", optional + 92, optional + 96
    elif magic == 0x20B:
        kind, directory_count_off, directories_off = "PE32+", optional + 108, optional + 112
    else:
        raise PEError(f"Unsupported optional-header magic: 0x{magic:04X}")

    entry_rva = u32(data, optional + 16)
    image_base = u32(data, optional + 28) if magic == 0x10B else struct.unpack_from("<Q", data, optional + 24)[0]
    size_headers = u32(data, optional + 60)
    number_dirs = u32(data, directory_count_off) if directory_count_off + 4 <= optional + optional_size else 0

    section_off = optional + optional_size
    sections = []
    for i in range(section_count):
        off = section_off + i * 40
        if off + 40 > len(data):
            raise PEError("Truncated section table")
        name = data[off:off + 8].split(b"\0", 1)[0].decode("ascii", "replace")
        virtual_size, virtual_address, raw_size, raw_ptr = struct.unpack_from("<IIII", data, off + 8)
        sections.append({"name": name, "va": virtual_address, "vsize": virtual_size,
                         "raw": raw_ptr, "raw_size": raw_size})

    def rva_to_offset(rva):
        if rva < size_headers and rva < len(data):
            return rva
        for s in sections:
            span = max(s["vsize"], s["raw_size"])
            if s["va"] <= rva < s["va"] + span:
                off = s["raw"] + (rva - s["va"])
                if off < len(data):
                    return off
        raise PEError(f"RVA 0x{rva:X} does not map to file data")

    imports = []
    if number_dirs > DIRECTORY_IMPORT and directories_off + 16 <= optional + optional_size:
        import_rva, import_size = struct.unpack_from("<II", data, directories_off + DIRECTORY_IMPORT * 8)
        if import_rva and import_size:
            desc = rva_to_offset(import_rva)
            for _ in range(4096):
                if desc + 20 > len(data):
                    raise PEError("Truncated import descriptor table")
                original, timestamp, chain, name_rva, first_thunk = struct.unpack_from("<IIIII", data, desc)
                if not any((original, timestamp, chain, name_rva, first_thunk)):
                    break
                name_off = rva_to_offset(name_rva)
                end = data.find(b"\0", name_off)
                if end < 0:
                    raise PEError("Unterminated import module name")
                imports.append(data[name_off:end].decode("ascii", "replace"))
                desc += 20

    return {"machine": machine, "kind": kind, "entry": entry_rva, "image_base": image_base,
            "sections": sections, "imports": imports}


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("executable", type=Path)
    args = ap.parse_args()
    try:
        info = parse_pe(args.executable.read_bytes())
    except (OSError, PEError, struct.error) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2

    machine = info["machine"]
    print(f"Format:      {info['kind']}")
    print(f"Machine:     0x{machine:04X} ({MACHINES.get(machine, 'unknown')})")
    print(f"Image base:  0x{info['image_base']:X}")
    print(f"Entry RVA:   0x{info['entry']:X}")
    print(f"Sections:    {len(info['sections'])}")
    for s in info["sections"]:
        print(f"  {s['name']:<8} RVA=0x{s['va']:08X} virtual=0x{s['vsize']:X} raw=0x{s['raw']:X}+0x{s['raw_size']:X}")
    print(f"Imports:     {len(info['imports'])} modules")
    for name in info["imports"]:
        print(f"  {name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

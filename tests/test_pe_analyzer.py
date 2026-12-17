import importlib.util
import struct
import unittest
from pathlib import Path

ANALYZER_PATH = Path(__file__).resolve().parents[1] / "tools" / "pe-analyzer" / "pe_analyzer.py"
SPEC = importlib.util.spec_from_file_location("pe_analyzer", ANALYZER_PATH)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Unable to load PE analyzer from {ANALYZER_PATH}")
pe_analyzer = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(pe_analyzer)
PEError = pe_analyzer.PEError
parse_pe = pe_analyzer.parse_pe


def make_minimal_pe64():
    data = bytearray(0x200 + 0x200)
    data[0:2] = b"MZ"
    struct.pack_into("<I", data, 0x3C, 0x80)
    data[0x80:0x84] = b"PE\0\0"
    coff = 0x84
    struct.pack_into("<HHIIIHH", data, coff, 0x8664, 1, 0, 0, 0, 0xF0, 0x0022)
    opt = coff + 20
    struct.pack_into("<H", data, opt, 0x20B)
    struct.pack_into("<I", data, opt + 16, 0x1000)
    struct.pack_into("<Q", data, opt + 24, 0x140000000)
    struct.pack_into("<I", data, opt + 60, 0x200)
    struct.pack_into("<I", data, opt + 108, 16)
    section = opt + 0xF0
    data[section:section + 8] = b".text\0\0\0"
    struct.pack_into("<IIII", data, section + 8, 0x100, 0x1000, 0x200, 0x200)
    return bytes(data)


class PEAnalyzerTests(unittest.TestCase):
    def test_reads_pe32_plus_headers_and_sections(self):
        info = parse_pe(make_minimal_pe64())
        self.assertEqual(info["kind"], "PE32+")
        self.assertEqual(info["machine"], 0x8664)
        self.assertEqual(info["entry"], 0x1000)
        self.assertEqual(info["image_base"], 0x140000000)
        self.assertEqual(info["sections"][0]["name"], ".text")
        self.assertEqual(info["imports"], [])

    def test_rejects_non_pe_input(self):
        with self.assertRaises(PEError):
            parse_pe(b"not a PE executable")


if __name__ == "__main__":
    unittest.main()

import tempfile
import unittest
from pathlib import Path
import subprocess
import sys

SCRIPT = Path(__file__).parents[1] / "patch_winlator.py"

class PatchScriptTests(unittest.TestCase):
    def test_fails_cleanly_for_missing_source(self):
        with tempfile.TemporaryDirectory() as tmp:
            result = subprocess.run(
                [sys.executable, str(SCRIPT), str(Path(tmp) / "missing")],
                text=True, capture_output=True,
            )
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Winlator source not found", result.stderr)

if __name__ == "__main__":
    unittest.main()

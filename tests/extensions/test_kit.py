import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

CLI = Path(__file__).resolve().parents[2] / "scripts/victor-extensions/vext.py"


class DeveloperKit(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def cli(self, *args, error=False):
        run = subprocess.run([sys.executable, str(CLI), *args], cwd=self.root,
                             capture_output=True, text=True, timeout=10)
        self.assertEqual(run.returncode, int(error), run.stderr)
        if error:
            self.assertFalse(run.stdout)
            return run.stderr
        return json.loads(run.stdout)

    def new(self, name, ident="demo.card", *args, error=False):
        return self.cli("new", name, "--id", ident, "--name", "Example", *args, error=error)

    def test_all_hosts_and_kinds(self):
        for host in ("VictorSuite", "VictorRoot", "VictorFiles"):
            for ext in ("vext", "vflow", "vtheme"):
                name = host + "." + ext
                self.new(name, "demo.test", "--host", host)
                self.assertEqual(self.cli("check", "--host", host, name)["grants"], [])

    def test_existing_file_preserved(self):
        path = self.root / "a.vext"
        path.write_bytes(b"original")
        self.new(path.name, error=True)
        self.assertEqual(path.read_bytes(), b"original")

    def test_dependencies(self):
        self.new("a.vext")
        self.new("b.vflow", "demo.flow", "--require", "demo.card@1.0.0")
        self.assertIn("missing dependency", self.cli("check", "b.vflow", error=True))
        result = self.cli("check", "b.vflow", "a.vext")
        self.assertEqual(result["packages"][0]["manifest"]["id"], "demo.card")

    def test_no_invalid_output(self):
        self.new("bad.vtheme", "demo.theme", "--request", "root", error=True)
        self.assertFalse((self.root / "bad.vtheme").exists())

    def test_diff(self):
        self.new("old.vflow")
        self.new("new.vflow", "demo.card", "--request", "plugins.summary", "--request", "toolbox.summary")
        change = self.cli("diff", "--old", "old.vflow", "--new", "new.vflow")["changes"][0]
        self.assertEqual(change["requestsAdded"], ["toolbox.summary"])
        self.assertTrue(change["sameVersionChangedBytes"])

    def test_mixed_hosts(self):
        self.new("a.vext", "demo.test", "--host", "VictorFiles")
        self.assertIn("host mismatch", self.cli("check", "a.vext", error=True))

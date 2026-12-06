"""Unit-level smoke orchestration fixtures; the CI SDK run is the real APK test."""
import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("vsbuild_smoke", ROOT / "scripts/vsbuild_smoke.py")
SMOKE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(SMOKE)


class SmokeTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.sdk = self.root / "sdk"
        self.jdk = self.root / "jdk"
        self.tools = self.sdk / "build-tools/36.0.0"
        self.jar = self.sdk / "platforms/android-36/android.jar"
        self.jar.parent.mkdir(parents=True)
        self.jar.write_bytes(b"fixture")
        for path in [self.jdk / "bin" / n for n in ("java", "javac", "keytool")] + [
            self.tools / n for n in ("aapt2", "d8", "zipalign", "apksigner")
        ]:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text("#!/bin/sh\nexit 1\n")
            path.chmod(0o700)

    def run_smoke(self, runner):
        return SMOKE.smoke(self.sdk, self.jdk, 36, "36.0.0", runner=runner)

    def test_missing_tool_stops_before_execution(self):
        (self.tools / "d8").unlink()
        calls = []
        with self.assertRaises(SMOKE.SmokeFailure) as error:
            self.run_smoke(lambda *args: calls.append(args))
        self.assertEqual(error.exception.stage, "preflight")
        self.assertEqual(error.exception.reason, "missing_or_nonexecutable_d8")
        self.assertEqual(calls, [])

    def test_zero_exit_without_class_cannot_pass(self):
        calls = []
        with self.assertRaises(SMOKE.SmokeFailure) as error:
            self.run_smoke(lambda name, *args: calls.append(name))
        self.assertEqual(error.exception.reason, "missing_class")
        self.assertEqual(calls, ["javac"])

    def test_failed_dex_stage_stops_and_cleans_temp(self):
        calls = []
        work = []
        def runner(name, argv, cwd, env):
            calls.append(name)
            work.append(cwd)
            if name == "javac":
                out = cwd / "classes/ai/victorious/buildsmoke/SmokeActivity.class"
                out.parent.mkdir(parents=True)
                out.write_bytes(b"fixture")
            else:
                raise SMOKE.SmokeFailure(name, "nonzero_exit")
        with self.assertRaises(SMOKE.SmokeFailure) as error:
            self.run_smoke(runner)
        self.assertEqual(error.exception.stage, "d8")
        self.assertEqual(calls, ["javac", "d8"])
        self.assertFalse(work[0].exists())

    def test_all_stages_and_outputs_required(self):
        calls = []
        work = []
        def runner(name, argv, cwd, env):
            calls.append(name)
            work.append(cwd)
            self.assertEqual(env["JAVA_HOME"], str(self.jdk))
            if name == "javac":
                out = cwd / "classes/ai/victorious/buildsmoke/SmokeActivity.class"
                out.parent.mkdir(parents=True)
                out.write_bytes(b"fixture")
            elif name == "d8":
                (cwd / "dex/classes.dex").write_bytes(b"dex\nfixture")
            elif name == "aapt2":
                with zipfile.ZipFile(cwd / "raw.apk", "w") as apk:
                    apk.writestr("AndroidManifest.xml", b"fixture")
            elif name == "zipalign":
                (cwd / "aligned.apk").write_bytes((cwd / "raw.apk").read_bytes())
            elif name == "sign":
                (cwd / "signed.apk").write_bytes((cwd / "aligned.apk").read_bytes())
        report = self.run_smoke(runner)
        self.assertEqual(report["status"], "smoke_passed")
        self.assertEqual(len(report["apk_sha256"]), 64)
        self.assertGreater(report["apk_bytes"], 0)
        self.assertEqual(calls, ["javac", "d8", "aapt2", "zipalign", "keytool", "sign",
                                 "verify_signature", "verify_alignment"])
        self.assertFalse(work[0].exists())


if __name__ == "__main__":
    unittest.main()

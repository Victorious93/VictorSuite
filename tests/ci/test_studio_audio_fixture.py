"""Offline regressions for exact, bounded Voice Studio QA inputs."""
import hashlib
import json
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest
import wave

TOOL = Path(__file__).resolve().parents[1] / "studio" / "audio_fixture.py"


class StudioAudioFixtureTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.path = Path(self.directory.name) / "sample.wav"

    def invoke(self, *args):
        return subprocess.run([sys.executable, str(TOOL), *map(str, args)],
                              capture_output=True, text=True)

    def fixture(self, *, frames=1600, channels=1, rate=16000, width=2):
        with wave.open(str(self.path), "wb") as output:
            output.setnchannels(channels)
            output.setsampwidth(width)
            output.setframerate(rate)
            output.writeframes(bytes(frames * channels * width))

    def test_inspect_reports_exact_bytes_and_duration(self):
        self.fixture()
        response = self.invoke("inspect", self.path)
        self.assertEqual(0, response.returncode, response.stderr)
        self.assertEqual({
            "sha256": hashlib.sha256(self.path.read_bytes()).hexdigest(),
            "sample_rate_hz": 16000, "channels": 1,
            "sample_width_bytes": 2, "frames": 1600,
            "duration_ms": 100, "kind": "canonical_pcm_wav"
        }, json.loads(response.stdout))

    def test_wrong_format_is_rejected(self):
        for settings in [{"channels": 2}, {"rate": 44100}, {"width": 1}]:
            with self.subTest(settings=settings):
                self.fixture(**settings)
                result = self.invoke("inspect", self.path)
                self.assertNotEqual(0, result.returncode)
                self.assertNotIn("sha256", result.stdout)

    def test_truncated_inconsistent_or_trailing_bytes_are_rejected(self):
        self.fixture()
        valid = self.path.read_bytes()
        for data in (valid[:-1], valid + b"x",
                     valid[:4] + struct.pack("<I", 0) + valid[8:],
                     valid[:40] + struct.pack("<I", 0) + valid[44:]):
            with self.subTest(length=len(data)):
                self.path.write_bytes(data)
                self.assertNotEqual(0, self.invoke("inspect", self.path).returncode)

    def test_size_and_empty_bounds(self):
        for frames, expected in [(0, False), (480000, True), (480001, False)]:
            with self.subTest(frames=frames):
                self.fixture(frames=frames)
                self.assertEqual(expected, self.invoke("inspect", self.path).returncode == 0)

    def test_generated_samples_are_deterministic_and_distinct(self):
        for kind in ("silence", "tone"):
            first = self.path.with_name(kind + "-1.wav")
            second = self.path.with_name(kind + "-2.wav")
            for path in (first, second):
                result = self.invoke("generate", kind, path)
                self.assertEqual(0, result.returncode, result.stderr)
                inspected = json.loads(self.invoke("inspect", path).stdout)
                self.assertEqual(16000, inspected["frames"])
            self.assertEqual(first.read_bytes(), second.read_bytes())
        self.assertNotEqual(self.path.with_name("silence-1.wav").read_bytes(),
                            self.path.with_name("tone-1.wav").read_bytes())

    def test_generator_never_overwrites_existing_file(self):
        self.path.write_bytes(b"keep")
        self.assertNotEqual(0, self.invoke("generate", "tone", self.path).returncode)
        self.assertEqual(b"keep", self.path.read_bytes())


if __name__ == "__main__":
    unittest.main()

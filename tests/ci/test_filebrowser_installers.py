"""Victorious Framework: the bundled File Browser installers stay safe and in sync.

The app runs the script inside each zip in app/src/main/assets/zipcommand/, not the loose .sh
copy. Before 2026-12-12 the two had drifted: the zips still downloaded a binary over plain HTTP
from a third-party host. These checks keep the zip and the .sh identical and the download pinned.
"""
from pathlib import Path
import re
import unittest
import zipfile

ASSETS = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "zipcommand"
ARCHES = ("arm64", "arm", "amd", "386")


class FileBrowserInstallerTests(unittest.TestCase):
    def script(self, arch):
        name = f"filebrowser_{arch}.sh"
        with zipfile.ZipFile(ASSETS / f"filebrowser_{arch}.zip") as archive:
            self.assertEqual([name], archive.namelist())
            return archive.read(name).decode("utf-8"), (ASSETS / name).read_text("utf-8")

    def test_zip_matches_the_loose_script(self):
        for arch in ARCHES:
            zipped, loose = self.script(arch)
            self.assertEqual(loose, zipped, arch)

    def test_download_is_https_from_the_official_release_and_hash_checked(self):
        for arch in ARCHES:
            text, _ = self.script(arch)
            # The only plain-http address allowed is the local one shown to the owner.
            self.assertIsNone(re.search(r"http://(?!127\.0\.0\.1:19957)", text), arch)
            self.assertIn('URL="https://github.com/filebrowser/filebrowser/releases/download/', text)
            self.assertRegex(text, r"\nSHA256=[0-9a-f]{64}\n")
            self.assertIn('sha256sum -c -', text)
            self.assertIn("\nset -e\n", text)

    def test_no_default_password_and_no_all_interfaces_listener(self):
        for arch in ARCHES:
            text, _ = self.script(arch)
            self.assertNotIn("0.0.0.0", text, arch)
            self.assertNotIn("19951", text, arch)
            self.assertIsNone(re.search(r"users add admin admin\b", text), arch)


if __name__ == "__main__":
    unittest.main()

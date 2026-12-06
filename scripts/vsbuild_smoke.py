#!/usr/bin/env python3
"""Build and verify a disposable, fixed APK using an explicitly selected SDK/JDK.

No project code, downloads, Gradle, device install, or production signing keys.
Only run with SDK/JDK installations you trust.
"""
import argparse
import hashlib
import json
import os
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

PACKAGE = "ai.victorious.buildsmoke"
PASSWORD = "disposable-smoke-key"
MIN_API = 23


class SmokeFailure(Exception):
    def __init__(self, stage, reason):
        self.stage = stage
        self.reason = reason


def run_stage(stage, argv, cwd, env):
    try:
        result = subprocess.run(
            [str(arg) for arg in argv], cwd=cwd, env=env,
            stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL, timeout=45, check=False,
        )
    except subprocess.TimeoutExpired:
        raise SmokeFailure(stage, "timeout") from None
    except OSError:
        raise SmokeFailure(stage, "cannot_execute") from None
    if result.returncode:
        raise SmokeFailure(stage, "nonzero_exit")


def smoke(sdk, jdk, api, version, runner=run_stage):
    sdk, jdk = Path(sdk).resolve(), Path(jdk).resolve()
    tools = sdk / "build-tools" / version
    android_jar = sdk / "platforms" / f"android-{api}" / "android.jar"
    if not android_jar.is_file():
        raise SmokeFailure("preflight", "missing_android_jar")
    for path in (jdk / "bin" / "java", jdk / "bin" / "javac", jdk / "bin" / "keytool",
                 tools / "aapt2", tools / "d8", tools / "zipalign", tools / "apksigner"):
        if not path.is_file() or not os.access(path, os.X_OK):
            raise SmokeFailure("preflight", "missing_or_nonexecutable_" + path.name)
    env = os.environ.copy()
    for key in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"):
        env.pop(key, None)
    env["JAVA_HOME"] = str(jdk)
    env["ANDROID_HOME"] = str(sdk)
    env["ANDROID_SDK_ROOT"] = str(sdk)
    env["PATH"] = str(jdk / "bin") + os.pathsep + env.get("PATH", "")
    with tempfile.TemporaryDirectory(prefix="vsbuild-smoke-") as temp:
        root = Path(temp)
        classes = root / "classes"
        dex = root / "dex"
        classes.mkdir()
        dex.mkdir()
        source = root / "SmokeActivity.java"
        source.write_text(
            "package " + PACKAGE + ";\n"
            "public final class SmokeActivity extends android.app.Activity {}\n",
            encoding="utf-8",
        )
        manifest = root / "AndroidManifest.xml"
        manifest.write_text(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
            f'package="{PACKAGE}" android:versionCode="1" android:versionName="1">\n'
            f'<uses-sdk android:minSdkVersion="{MIN_API}" android:targetSdkVersion="{api}"/>\n'
            '<application android:label="VictorSuite smoke">'
            '<activity android:name=".SmokeActivity" android:exported="false"/>'
            '</application></manifest>\n',
            encoding="utf-8",
        )
        def stage(name, *argv):
            runner(name, argv, root, env)

        stage("javac", jdk / "bin" / "javac", "-source", "8", "-target", "8",
              "-classpath", android_jar, "-d", classes, source)
        class_file = classes / "ai/victorious/buildsmoke/SmokeActivity.class"
        if not class_file.is_file():
            raise SmokeFailure("javac", "missing_class")
        stage("d8", tools / "d8", "--lib", android_jar, "--min-api", str(MIN_API),
              "--output", dex, class_file)
        dex_file = dex / "classes.dex"
        if not dex_file.is_file():
            raise SmokeFailure("d8", "missing_dex")
        with dex_file.open("rb") as stream:
            if stream.read(4) != b"dex\n":
                raise SmokeFailure("d8", "invalid_dex_header")
        raw = root / "raw.apk"
        aligned = root / "aligned.apk"
        signed = root / "signed.apk"
        stage("aapt2", tools / "aapt2", "link", "-I", android_jar,
              "--manifest", manifest, "-o", raw)
        try:
            with zipfile.ZipFile(raw, "a") as apk:
                if "AndroidManifest.xml" not in apk.namelist() or "classes.dex" in apk.namelist():
                    raise SmokeFailure("package", "invalid_resource_apk")
                apk.write(dex_file, "classes.dex", compress_type=zipfile.ZIP_STORED)
        except (OSError, zipfile.BadZipFile):
            raise SmokeFailure("package", "invalid_resource_apk") from None
        stage("zipalign", tools / "zipalign", "-f", "4", raw, aligned)
        key = root / "temporary.p12"
        stage("keytool", jdk / "bin" / "keytool", "-genkeypair", "-alias", "smoke",
              "-keyalg", "RSA", "-keysize", "2048", "-validity", "1",
              "-dname", "CN=VictorSuite Smoke", "-storetype", "PKCS12",
              "-keystore", key, "-storepass", PASSWORD, "-keypass", PASSWORD, "-noprompt")
        stage("sign", tools / "apksigner", "sign", "--ks", key,
              "--ks-key-alias", "smoke", "--ks-pass", "pass:" + PASSWORD,
              "--key-pass", "pass:" + PASSWORD, "--out", signed, aligned)
        stage("verify_signature", tools / "apksigner", "verify", signed)
        stage("verify_alignment", tools / "zipalign", "-c", "4", signed)
        try:
            with zipfile.ZipFile(signed) as apk:
                if not {"AndroidManifest.xml", "classes.dex"}.issubset(apk.namelist()) or apk.testzip() is not None:
                    raise SmokeFailure("verify_archive", "invalid_apk")
            digest = hashlib.sha256()
            with signed.open("rb") as stream:
                for chunk in iter(lambda: stream.read(65536), b""):
                    digest.update(chunk)
            return {"status": "smoke_passed", "apk_sha256": digest.hexdigest(),
                    "apk_bytes": signed.stat().st_size}
        except (OSError, zipfile.BadZipFile):
            raise SmokeFailure("verify_archive", "invalid_apk") from None


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk", default=os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT"))
    parser.add_argument("--jdk", default=os.getenv("JAVA_HOME"))
    parser.add_argument("--api", required=True, type=int)
    parser.add_argument("--build-tools", required=True)
    args = parser.parse_args(argv)
    if not args.sdk or not args.jdk or not MIN_API <= args.api <= 999:
        parser.error("select SDK, JDK and API 23 or higher")
    if len(args.build_tools) > 24 or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", args.build_tools):
        parser.error("select a stable numeric build-tools version")
    report = {"schema_version": 1, "api": args.api, "build_tools": args.build_tools,
              "device_install_verified": False, "gradle_verified": False}
    try:
        report.update(smoke(args.sdk, args.jdk, args.api, args.build_tools))
    except SmokeFailure as exc:
        report.update(status="smoke_failed", stage=exc.stage, reason=exc.reason)
    except (OSError, ValueError):
        report.update(status="smoke_failed", stage="filesystem", reason="invalid_or_unavailable")
    print(json.dumps(report, sort_keys=True))
    return 0 if report["status"] == "smoke_passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())

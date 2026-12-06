# Android build readiness — initial AndroidHarness-inspired integration

Run from a VictorSuite checkout (Python 3 required):

```sh
python3 scripts/vsbuild_doctor.py --api 36 --build-tools 36.0.0
# Or select an explicit toolchain:
python3 scripts/vsbuild_doctor.py --sdk /path/to/sdk --jdk /path/to/jdk --api 35 --build-tools 35.0.0
python3 -m unittest discover -s tests/ai-agents -p 'test_vsbuild_doctor.py' -v
```

The doctor inventories SDK platform, aapt2, D8, apksigner, zipalign and Java/Javac.
It detects non-executable files and ELF architecture mismatch (e.g. desktop
x86-64 aapt2 on ARM64 Android). It never installs packages, runs any tool,
starts Gradle, invokes privileged operations, or returns environment paths
or secrets. Exit 0 means prerequisites appear present, **not** a verified
build. Exit 1 identifies incomplete/incompatible prerequisites; exit 2
indicates invalid or conflicting configuration. Scripts and ELF headers
are presence hints only: interpreter, libc, JDK version, Gradle/AGP/NDK
compatibility and APK production still require an authorized smoke build.

Schema version 1 is an initial machine-readable inventory for future
DroidCommand Forge integration. A consumer must not promote the
present_unverified state to build-ready. The diagnostic is included in the AI Coding Agents pack. After the owner
installs that pack, run `python3 "$PREFIX/bin/vsbuild_doctor.py" --api 36 --build-tools 36.0.0`.
No SDK is installed by this diagnostic.

## Remaining work
- Verify ARM64-native or compatible build tooling and package provenance.
- Add explicit, pinned toolchain installation with storage/network approval.
- Validate JDK/Gradle/AGP/NDK compatibility with real project builds.
- Verify pack installation on-device and invoke the installed diagnostic through existing VictorSuite IPC.
- Route verified Android/PC build results to DroidCommand Forge; no duplicate
  fleet scheduler. Test on rooted and unrooted physical phones.
- Preserve existing VictorSuite terminal, permissions, and signing policy.

Reference: https://github.com/Sanuu7/AndroidHarness (documented on-device
Android build tooling). Original implementation; no upstream code copied.

## Disposable APK execution smoke test

After installing the owner-selected AI Coding Agents pack and a trusted SDK/JDK:

```sh
python3 "$PREFIX/bin/vsbuild_smoke.py" --sdk "$ANDROID_HOME" --jdk "$JAVA_HOME" --api 36 --build-tools 36.0.0
```

This runs javac, D8, AAPT2, ZIP alignment, disposable-key signing, signature verification and ZIP integrity checks against a fixed minimal Java Activity. It requires no project checkout, Gradle, downloads or root. It never installs an APK, uses production keys or retains the temporary APK/keystore. The JSON report includes the APK digest and size on success; failures identify a stage, not arbitrary compiler output. The selected executables must be trusted; this is not a sandbox. An ARM phone may lack compatible native Android SDK binaries. A host CI smoke pass does not prove ARM Android execution, Gradle compatibility, or installation. The existing build workflow is extended to test the real SDK on its Linux runner; fixture tests exercise orchestration only. No automatic remote invocation is wired yet.

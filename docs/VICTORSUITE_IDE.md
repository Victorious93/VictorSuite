# VictorSuite IDE

## Fleet Guide handbook update

Choose Android IDE in the menu. No second IDE, desktop or companion app is required to edit files. The UI and runner are implemented in VictorSuite. Android Code Studio and VoiceStudio are feature references. Neither application is embedded.

1. Initialize the terminal and put a trusted Gradle project under $HOME. Choose Project and open a source file. The browser skips .git, .gradle and build directories and rejects linked paths.
2. Use Find, Next, Go to line or Indent. Swipe the tool rows horizontally on small screens. An asterisk marks edits. Save replaces the project file after checking its original content. Reload or use Save copy if another editor changed it. Open uses the system picker for external documents. Those use Save copy only. Input is UTF-8 up to 64 KiB. The editor holds 65,536 UTF-16 units.
3. Gradle searches parent directories for gradlew. Confirm only trusted projects. Build scripts run under the app account. Install a compatible JDK with java on the VictorSuite prefix bin path and configure the Android SDK in local.properties or $HOME/android-sdk. Android builds may need a host-compatible aapt2 override in gradle.properties. The runner uses prefix bash directly and does not load shell startup files. Dependencies may require network access.
4. Choose assembleDebug, test, lint or tasks. Inspect the exit status and last 24,000 characters of output. Close requests termination of the wrapper process. Child processes may continue. Keep the activity open during builds. Rotation can interrupt work.
5. Dictate inserts the recognition result at the selection. Android may use a network provider even when asked for offline recognition. Avoid sensitive text. Voice lists voices the installed TTS provider marks offline. Select text and tap Read, or read the full draft within the provider input limit. Stop ends playback. Speed adjusts the rate.

## Editing code offline

- In Project, browse to the destination folder and tap New file. Use up to 127 letters (ASCII), digits, underscores, dots or hyphens. Begin with a letter, digit or underscore. Creating an empty file never replaces an existing file.
- Files opened from Project ending in .java, .kt, .kts or .gradle receive basic keyword, string and comment colors after typing pauses. To keep large files responsive, coloring stops at 1,200 spans. The saved text contains no styling.
- Type a prefix such as `ret` and tap Complete in the top row. Scroll the row sideways if necessary. Selecting a suggestion replaces the identifier at the cursor. The editor offers up to 24 case-sensitive matches from common Java/Kotlin keywords and names in this document. These suggestions work offline and have no type or project awareness.

## Verification

Run `bash tests/studio/test.sh` with JDK 17 and Bash on Linux. The wrapper fixture checks arguments, not a real Android build.

Device checks pending. Test without a companion IDE installed, create a Kotlin file, check colors and completion, save and reopen it, reject conflicting edits, cancel a picker, build a sample debug APK, inspect failed tests, rotate with edits, and try dictation and playback with available and missing providers. Track remaining work in ROADMAP.md.

## Isolated audio fixture testing (developer groundwork)

VirtuMic ([upstream documentation](https://gitlab.com/IndiDevs/VirtuMic/-/raw/main/README.md), [MIT license](https://gitlab.com/IndiDevs/VirtuMic/-/raw/main/LICENSE)) is a design reference only. Its README warns that the service has not been security-hardened, and call support is planned. Do not install or embed its privileged audio routing. Voice Studio remains app-local; no microphone substitution, capture of other apps, call injection, elevated permissions or new service.

First, standardize a repeatable QA input locally. The developer tool needs Python 3 only, creates one-second synthetic silence or a low-level test signal, and prints a SHA-256 identifier, frame count, sample format and duration (whole milliseconds, rounded down). It refuses noncanonical WAVs, empty or over-30-second inputs, truncated or trailing data and existing output files. It does not create speech or test recognition accuracy.

```bash
python3 tests/studio/audio_fixture.py generate silence /tmp/studio-silence.wav
python3 tests/studio/audio_fixture.py generate tone /tmp/studio-tone.wav
python3 tests/studio/audio_fixture.py inspect /tmp/studio-tone.wav
python3 -m unittest discover -s tests/ci -p 'test_studio_audio_fixture.py' -v
```

Next, add an app-local **Audio test** view: import an explicitly selected bounded fixture, show its format and digest, preview only on tap, and stop/release on backgrounding or cancellation. For recognition tests, use a fixed set of owner-approved or suitably licensed speech samples and an explicitly selected offline recognizer (or a reviewed paired PC endpoint); compare transcript/rubric, latency and actual backend against the same digest. If an engine accepts only live microphone input, report unsupported rather than substitute the system microphone. Do not upload or train on personal recordings automatically. Test rejected/oversized inputs, no playback after cancel, no network fallback and exact repeatability before device verification. No Android preview or transcription path is implemented by this fixture tool.

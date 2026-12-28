# VictorSuite IDE

## Fleet Guide handbook update

Choose Android IDE in the menu. No second IDE, desktop or companion app is required to edit files. The UI and runner are implemented in VictorSuite. Android Code Studio and VoiceStudio are feature references. Neither application is embedded.

1. Initialize the terminal and put a trusted Gradle project under $HOME. Choose Project and open a source file. The browser skips .git, .gradle and build directories and rejects linked paths.
2. Use Find, Next, Go to line or Indent. Swipe the tool rows horizontally on small screens. An asterisk marks edits. Save replaces the project file after checking its original content. Reload or use Save copy if another editor changed it. Open uses the system picker for external documents. Those use Save copy only. Input is UTF-8 up to 64 KiB. The editor holds 65,536 UTF-16 units.
3. Gradle searches parent directories for gradlew. Confirm only trusted projects. Build scripts run under the app account. Install a compatible JDK with java on the VictorSuite prefix bin path and configure the Android SDK in local.properties or $HOME/android-sdk. Android builds may need a host-compatible aapt2 override in gradle.properties. The runner uses prefix bash directly and does not load shell startup files. Dependencies may require network access.
4. Choose assembleDebug, test, lint or tasks. Inspect the exit status and last 24,000 characters of output. Close requests termination of the wrapper process. Child processes may continue. Keep the activity open during builds. Rotation can interrupt work.
5. Dictate inserts the recognition result at the selection. Android may use a network provider even when asked for offline recognition. Avoid sensitive text. Voice lists voices the installed TTS provider marks offline. Select text and tap Read, or read the full draft within the provider input limit. Stop ends playback. Speed adjusts the rate.

## Verification

Run `bash tests/studio/test.sh` with JDK 17 and Bash on Linux. The wrapper fixture checks arguments, not a real Android build.

Device checks pending. Test without a companion IDE installed, edit and reopen a Kotlin file, reject conflicting edits, cancel a picker, build a sample debug APK, inspect failed tests, rotate with edits, and try dictation and playback with available and missing providers. Track remaining work in ROADMAP.md.

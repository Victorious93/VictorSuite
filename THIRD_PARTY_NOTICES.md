# Third-party notices

VictorSuite is free software released under the **GNU General Public License v3** (see [LICENSE.md](LICENSE.md)).
It is a **modified version** (GPLv3 §5a) of the projects below. All original copyright notices in source files are kept
unchanged; this file adds credits, it does not replace any of them.

## Upstream projects

| Project | Authors | Licence | Source |
|---|---|---|---|
| Termux app (terminal, bootstrap, `RUN_COMMAND`) | Fredrik Fornwall and the Termux developers | GPLv3 (some parts Apache-2.0, see below) | https://github.com/termux/termux-app |
| Termux:API (`termux-api-lib`; via Victorious93/VictorAPI `7f2b91e8`) | Termux developers | GPLv3 (README; upstream has no LICENSE file) | https://github.com/termux/termux-api |
| Termux:Boot (`com.termux.victor.boot`, boot runner; via the Victorious93/VictorBoot fork) | Termux developers | GPLv3 | https://github.com/termux/termux-boot |
| Termux:Styling (`com.termux.victor.styling`, colour and font picker; via the Victorious93/VictorStyling fork) | Termux developers | GPLv3 | https://github.com/termux/termux-styling |
| Termux:Widget (`com.termux.victor.widget`, home-screen shortcuts; via the Victorious93/VictorWidget fork) | Termux developers | GPLv3 | https://github.com/termux/termux-widget |
| Termux:Float (`com.termux.victor.floating`, floating terminal window; via the Victorious93/VictorFloat fork @ `c01283f`) | Termux developers | GPLv3 | https://github.com/termux/termux-float |
| Termux:GUI (`termux-gui-lib`, `termux-gui-hbuffers`; via Victorious93/VictorGUI `50f128a`) | tareksander and the Termux developers | GPLv3 | https://github.com/termux/termux-gui |
| Tessera (`com.termux.victor.process.PhantomLimit`, background process limit check and fix; adapted from release 0.9.0) | Daryan Kamaran Karim | GPL-3.0-or-later | https://github.com/daryan044/tessera-linux |
| ZFileManager (base of the `z_file/` module) | zippo88888888 | Apache-2.0 | https://github.com/zippo88888888/ZFileManager |
| ZeroTermux (`com.termux.zerocore` code, now `com.termux.victor`; drawer tools, management features) | hanxinhao000 | GPLv3 only | https://github.com/hanxinhao000/ZeroTermux |
| Terminal Emulator for Android (`terminal-view`, `terminal-emulator`) | Jack Palevich | Apache-2.0 | https://github.com/jackpal/Android-Terminal-Emulator |
| libcore/ojluni (`com.termux.shared.file`) | The Android Open Source Project / Oracle | GPLv2 with Classpath exception | https://cs.android.com/android/platform/superproject/+/android-11.0.0_r3:libcore/ojluni/ |
| libsuperuser (`StreamGobbler`) | Chainfire | Apache-2.0 | https://github.com/Chainfire/libsuperuser |
| scrcpy (screen mirroring client; installed on the user's PC by the optional `pc/victor-pc-setup.sh --scrcpy` step, not bundled) | Genymobile (Romain Vimont and contributors) | Apache-2.0 | https://github.com/Genymobile/scrcpy |

### Termux:Widget (`com.termux.victor.widget`)

The in-app shortcuts widget is a modified, vendored copy of [termux/termux-widget](https://github.com/termux/termux-widget) (via [Victorious93/VictorWidget](https://github.com/Victorious93/VictorWidget)), licensed under GPLv3. Local changes include the `com.termux.victor.widget` package, a dark neon widget UI, execution through VictorSuite's own `TermuxService`, and a token stored in VictorSuite preferences rather than a `com.termux.widget` package context.

`NaturalOrderComparator` is Copyright (C) 2003 Pierre-Luc Paour, based on work by Martin Pool, provided under the zlib-style licence included in that source file (as-is, with the three redistribution conditions). Termux altered it to a static case-insensitive `compare` method.

### Termux:API (`termux-api-lib`)

The in-app Termux:API embed is a modified, vendored copy of [termux/termux-api](https://github.com/termux/termux-api) (currently pinned to the Victorious93/VictorAPI tip `7f2b91e8af23035138cb4fdf00de305259601824`). Upstream **states GPLv3 in its README** and does **not** ship a `LICENSE` file in the tree. VictorSuite treats that code as GPLv3, keeps original copyright notices in the source files, and records the licence here. Local embed changes (the Settings toggle, disabled-by-default components, and the helper retarget to `com.termux`) are described in `termux-api-lib/UPSTREAM.md`.

### Termux:GUI (`termux-gui-lib`, `termux-gui-hbuffers`)

The built-in Termux:GUI is a modified, vendored copy of [termux/termux-gui](https://github.com/termux/termux-gui) (via the Victorious93/VictorGUI fork, `50f128af2fd17ad2f3fbc4a912c3f3285730d4fd`), GPLv3 (`LICENSE` in the upstream tree). It is off by default. Local changes (the Settings toggle, disabled-by-default components, namespaced notification channels, renamed resources) are described in `termux-gui-lib/UPSTREAM.md`. Its protocol classes are generated at build time with protoc (BSD-3-Clause) and use the protobuf-javalite runtime (BSD-3-Clause).

### scrcpy (Genymobile)

scrcpy is Copyright (C) Genymobile, licensed under the Apache License 2.0 (https://www.apache.org/licenses/LICENSE-2.0).
VictorSuite does **not** vendor or bundle any scrcpy binary. The optional PC step (`pc/victor-pc-setup.sh --scrcpy`,
off by default) downloads the official release from https://github.com/Genymobile/scrcpy/releases on the user's PC
(checksum pinned in the script, GPG signature checked when `gpg` is available) or installs the Ubuntu package, and
the release tarball carries its own `LICENSE` file. The release also includes an `adb` binary from the Android platform-tools (AOSP; the Android SDK terms apply to
that binary), which stays inside the downloaded scrcpy directory. The My PC screen only shows setup guidance and
command lines for the stock Genymobile scrcpy client. The older in-app viewer under `victor/scrcpy` is not part of
this notice; its provenance has not been audited here.

Application icons in the historical ZeroTermux project are credited to the Alibaba Iconfont library.


## Bundled terminal fonts and colour schemes

The in-app Style picker vendors colour schemes and fonts from [Termux:Styling](https://github.com/termux/termux-styling) / [VictorStyling](https://github.com/Victorious93/VictorStyling) under `app/src/main/assets/styling/`. Each bundled font has a licence sidecar (`*.txt`) next to the `.ttf`. Shared licence texts are in `app/src/main/assets/styling/licenses/`. The picker itself is GPLv3 (see the row above).

### Fonts included

VictorSuite ships six fonts, chosen to keep the APK smaller. Each has a licence sidecar. The Style picker also offers **Default (built-in font)**, which writes an empty `~/.termux/font.ttf` marker and uses the terminal's built-in font.

| Font file | Licence |
|---|---|
| CascadiaCode.ttf | SIL Open Font License 1.1 |
| Fira-Code.ttf | SIL Open Font License 1.1 |
| Hack.ttf | Hack Open Font License 2.0 (OFL-style) and Bitstream Vera (see sidecar) |
| JetBrains-Mono.ttf | Apache License 2.0 |
| Source-Code-Pro.ttf | SIL Open Font License 1.1 |
| Ubuntu-Mono.ttf | Ubuntu Font Licence 1.0 (full text in `licenses/UBUNTU-FONT-LICENCE-1.0.txt`) |

### Fonts not bundled

These files are present in upstream Termux:Styling / VictorStyling but are **not** redistributed here.

Left out because the licence was unclear or not clearly redistributable:

| Font file (upstream) | Reason |
|---|---|
| Meslo.ttf | Name table still carries an Apple Inc. Menlo copyright; the bundled Apache notice covers later changes only, so redistribution of the font file is unclear. |
| Victor-Mono.ttf | Sidecar and name table state copyright only; no licence grant or licence URL was found. |

Left out to keep the APK smaller (licences were otherwise clear enough to vendor): Anonymous Pro (OFL 1.1), Bedstead Condensed (CC0 1.0), Courier Prime (OFL 1.1), D2 Coding (OFL 1.1), DejaVu Sans Mono (Bitstream Vera / DejaVu), Fantasque Sans Mono (OFL 1.1), Fira Mono (OFL 1.1), GNU FreeFont (GPLv3 with the font exception), Go Mono (BSD-style, Bigelow & Holmes / URW++), Hermit (OFL 1.1), Inconsolata (OFL 1.1), Iosevka (OFL 1.1), Liberation Mono (OFL 1.1), Monofur (freeware with bundled notice), Monoid (dual MIT / OFL 1.1), OpenDyslexic (CC BY 3.0 and Bitstream), Roboto Mono (Apache-2.0), Terminus (OFL 1.1).

Colour-scheme sidecar notices that shipped upstream (where present) are kept next to the `.properties` files. Victorious Neon is an original VictorSuite scheme.

## Bundled binaries in `app/libs`

These files are committed as prebuilt binaries. The **Status** column says whether the licence text and the matching
source code are known. GPLv3 §6 requires that we can offer the corresponding source for every GPL binary we ship.

| File | Package | Licence | Source / notes | Status |
|---|---|---|---|---|
| `avnc.aar` | `com.gaurav.avnc` | GPL-3.0 (bundles Apache-2.0, BSD libjpeg-turbo, X11, sshlib licence texts in `assets/license/`) | https://github.com/gujjwal00/avnc | OK – licence texts inside the aar |
| ~~`termux-x11.aar`~~ (removed 2026-12-22) | `com.termux.x11` | GPL-3.0 | Was a modified Termux:X11 build with no corresponding source. Removed with its prebuilt loader APKs and `libXlorie.so`; X11 now runs in the separate X11 app (Victorious93/VictorX11, built from source). `com.termux.victor.x11.X11Loader` is adapted from Termux:X11's `shell-loader` `Loader.java` (GPL-3.0, Termux developers). | Resolved |
| `stub/` module (was `stub.aar`) | `com.termux.x11.stub` | GPL-3.0 | Vendored source from https://github.com/termux/termux-x11 `shell-loader/stub` @ `6dfb8b4` | OK – source in repo (`stub/`) |
| `z_file/` module (was `z_file.aar`) | `com.zp.z_file` (contains `com.zp.z_file.victor.*`) | Apache-2.0 base (ZFileManager, zippo88888888) + GPL-3.0 ZeroTermux changes (hanxinhao000), GPL-3.0 as a whole | Vendored source from the `z_file/` module of https://github.com/msmt2017/new_ZeroTermux @ `f68fd87`; upstream base https://github.com/zippo88888888/ZFileManager. See `z_file/NOTICE.md` | OK – source in repo (`z_file/`) |
| `FHttpServer.aar` | `cn.hotapk.fhttpserver` | Unknown (hotapk FHttpServer) | https://github.com/hotapk/FHttpServer | ⚠️ **No licence text inside the aar – verify** |
| `qrcodecore.aar` | `cn.bingoogolapple.qrcode.core` | Apache-2.0 | https://github.com/bingoogolapple/BGAQRCode-Android | No licence text inside the aar |
| `zxing.aar` | `cn.bingoogolapple.qrcode.zxing` | Apache-2.0 (wraps ZXing, Apache-2.0) | https://github.com/bingoogolapple/BGAQRCode-Android | No licence text inside the aar |
| `jlan-5.jar` | `org.alfresco.jlan` | GPL (Alfresco JLAN; exact version – GPLv2/GPLv3/LGPL – **verify**) | Alfresco JLAN 5 source | ⚠️ **No licence text inside the jar** |
| `ftpserver-core-1.1.1-edited.jar` | `org.apache.ftpserver` | Apache-2.0 (locally edited build) | https://mina.apache.org/ftpserver-project/ | Licence + NOTICE in jar; edits not documented |
| `ftplet-api-1.1.1.jar` | `org.apache.ftpserver.ftplet` | Apache-2.0 | https://mina.apache.org/ftpserver-project/ | Licence + NOTICE in jar |
| `mina-core-2.0.16.jar` | `org.apache.mina` | Apache-2.0 | https://mina.apache.org/ | Licence + NOTICE in jar |
| `commons-codec-1.10-rep.jar` | `org.apache.commons.codec` (repackaged) | Apache-2.0 | https://commons.apache.org/proper/commons-codec/ | Licence + NOTICE in jar |
| `commons-logging-1.2.jar` | `org.apache.commons.logging` | Apache-2.0 | https://commons.apache.org/proper/commons-logging/ | Licence + NOTICE in jar |
| `commons-net-3.8.0.jar` | `org.apache.commons.net` | Apache-2.0 | https://commons.apache.org/proper/commons-net/ | Licence + NOTICE in jar |

### Open compliance items

1. `xh_lib.aar` has been removed: the helpers VictorSuite used are rewritten as VictorSuite-owned GPLv3 code in `com.termux.victor.util` (see [docs/LICENSE_AUDIT.md](docs/LICENSE_AUDIT.md)).
2. `FHttpServer.aar` and `jlan-5.jar` licences must be confirmed against upstream.
3. ~~`log4j-1.2.17.jar` is end-of-life with published CVEs.~~ Done: log4j 1.2.17 and `slf4j-log4j12` were removed; the only
   user was the slf4j binding for Apache FtpServer/MINA. slf4j now binds to `org.slf4j:slf4j-android` (MIT, logs to logcat).
4. ~~`termux-x11.aar` is a modified Termux:X11 build with no corresponding source found.~~ Done 2026-12-22: removed with its prebuilt loader APKs and `libXlorie.so`; X11 runs in the separate X11 app built from Victorious93/VictorX11 source (`docs/TESSERA_PLAN.md`, T2a). Device test pending.

## Libraries resolved from Maven / JitPack

Declared in `app/build.gradle`; licences as published by each project.

- `org.slf4j:slf4j-api:1.7.36` – MIT – https://www.slf4j.org/ – replaces bundled `slf4j-api-1.7.21.jar`.
- `com.github.mwiede:jsch:2.28.9` – Revised BSD (JSch, JZlib) and ISC (jBCrypt) – https://github.com/mwiede/jsch – Remote PC SSH and SFTP client. Licence texts ship inside the jar (`META-INF/LICENSE*.txt`). GPLv3-compatible.
- `org.slf4j:slf4j-android:1.7.36` – MIT (GPLv3-compatible) – https://www.slf4j.org/ – slf4j → Android `Log` binding, replaces log4j 1.2.17.

| Library | Licence |
|---|---|
| AndroidX (annotation, core, drawerlayout, preference, viewpager, swiperefreshlayout, lifecycle, security-crypto), Material Components | Apache-2.0 |
| Markwon | Apache-2.0 |
| Guava, Gson | Apache-2.0 |
| Kotlin coroutines | Apache-2.0 |
| libsu (topjohnwu) | Apache-2.0 |
| RootBeer | Apache-2.0 |
| libaums, libaums-httpserver, libaums-storageprovider | Apache-2.0 |
| usbdeviceenumerator | Apache-2.0 |
| AgentWeb | Apache-2.0 |
| XXPermissions | Apache-2.0 |
| OkGo, OkHttp | Apache-2.0 |
| Aria (me.laoyuyu.aria) | Apache-2.0 |
| SmartSwipe | Apache-2.0 |
| Glide | BSD / MIT / Apache-2.0 (see Glide LICENSE) |
| ImmersionBar | Apache-2.0 |
| ZXing core | Apache-2.0 |
| NanoHTTPD | BSD-3-Clause |
| jsoup | MIT |
| commons-fileupload | Apache-2.0 |
| dd-plist | MIT |
| adblib (tananaev) | BSD-3-Clause |
| jCIFS | LGPL-2.1 |
| `com.hzy:un7zip:1.7.1` (pinned; used by `z_file/` and the app for 7z restore) | Apache-2.0 wrapper (https://github.com/hzy3774/AndroidUn7zip); bundles native p7zip (LGPL-2.1+ with the unRAR restriction) – https://p7zip.sourceforge.net/ |
| fastandrutils (hotapk), switchbutton, numberprogressbar, colorseekbar, imagepicker, plugin-locale, RealtimeBlurView_v2 | Apache-2.0 (as published) – verify per release |
| Material Symbols (Google, `ic_ms_*.xml` vector drawables) | Apache-2.0 – https://github.com/google/material-design-icons |

If you are a copyright holder and something here is wrong or missing, please open an issue at
https://github.com/Victorious93/VictorSuite/issues.

# Hak5 Device Companion — Design Plan (VictorSuite)

**Status:** implementation underway. Phase 1 shipped (PR #22, branch `feature/hak5-companion-phase1`). Phase 2 shipped (branch `feature/hak5-companion-phase2`; see `docs/HAK5_COMPANION_PHASE2.md`). Originally revised 2026-10-15 after Victorious's review (see Decisions); phase-status updated 2026-10-17. **2026-12-18: D4 moves every Hak5 device into VictorSuite** (supersedes D3); new phases H1–H5 in §2.0.  
**Owner:** Victorious (GitHub [Victorious93](https://github.com/Victorious93)).  
**Repo:** private `Victorious93/VictorSuite` (Termux fork, package `com.termux`, `targetSdk` **28**).  
**Goal of this PR:** agree on scope, architecture, and safety before any feature code is written.

---

## 0. What we are building (plain words)

A **companion** inside VictorSuite that helps Victorious work with the Hak5 devices he owns (or is authorized to test). The original two are below; D4 adds the **LAN Turtle** and **Packet Squirrel Mark II** (§2.0):

1. **WiFi Pineapple Tetra** — a real network appliance with a web UI and a programmable JSON API. **VictorSuite** discovers it over Wi-Fi/LAN, authenticates, shows status, lists and runs modules/scripts, and keeps a command log.
2. **Plunder Bug** — a **passive** USB-C Ethernet tap with **no control API**. The companion role is **capture control** (start/stop `tcpdump` / pcap on the host that sees the tap interface) and **pcap viewing**, **not** remote command-and-control of the Bug itself. **This work lives in VictorSuite** (D4, which replaces the earlier RootForge split in D3).

This is for **authorized testing only**. Nothing in this plan auto-attacks, auto-runs offensive modules, or pretends the Plunder Bug is controllable like the Pineapple.

Related existing pieces in this repo (reuse, do not reinvent):

- Plugin framework (`com.termux.zerocore.plugin`) with an authorized-use gate and `PluginLogger` JSONL audit trail — see `PLUGINS.md`.
- Suite / two-APK strategy and `targetSdk` 28 rationale — see `docs/SUITE_PLAN.md`.
- OkHttp already on the classpath (`app/build.gradle`).
- `RUN_COMMAND` / `RunCommandService` for driving Termux-side scripts from the app.

---

## Decisions (locked by Victorious 2026-10-15)

| # | Decision | Effect on this plan |
|---|---|---|
| D1 | **Target is the WiFi Pineapple Tetra across all of its firmware versions** (6th-gen NANO/TETRA `/api/`). *(Updated 2026-10-15: support all firmware, not one named version.)* | One hardware model; firmware is what varies. Target the 6th-gen POST `/api/` + `apiToken` model. The companion **detects the firmware/API version at connect time and adapts**: probe capabilities, confirm module/action names against whatever firmware is actually running, and degrade gracefully on older or newer firmware (see §3.5). Module/action names are **validated at runtime against the connected device, never hardcoded blindly**. Mark 7 REST stays out of scope (Tetra only). |
| D2 | **Phase 1 connectivity is Wi-Fi/LAN management only.** | Phase 1 talks to the Pineapple over its management AP or LAN (default `172.16.42.1:1471`). **USB tether to the Pineapple is moved to a later enhancement**, not Phase 1. |
| D3 | **Ownership split: VictorSuite owns the Pineapple HTTP companion. RootForge owns USB and the Plunder Bug tap.** | VictorSuite (`com.termux`, `targetSdk` 28) builds the Pineapple screens, HTTP client, safety gate and audit log. RootForge (`ai.rootforge.os`, modern `targetSdk`, already owns USB/device control) builds Plunder Bug detection, capture and pcap viewing, plus any future USB tether. The two apps link to each other with a deep-link handoff. **Superseded by D4 on 2026-12-18.** |
| D4 | **All Hak5 devices live in VictorSuite** (owner, 2026-12-18: "All in VictorSuite"). Supersedes D3. | One Hak5 screen in VictorSuite lists every device (Pineapple Tetra, Plunder Bug, LAN Turtle, Packet Squirrel Mark II) behind one authorized-use gate and one audit log. RootForge drops its Hak5 work and keeps adb/fastboot/EDL. The separate `VictorHak` repo is retired and points here. Why D3 no longer holds: `targetSdk` 28 does not block the Android USB host API, a Plunder Bug or LAN Turtle shows up as an ordinary network interface that VictorSuite can read under `/sys/class/net`, and VictorSuite already ships the root shell, `tcpdump` path and JSch SSH that capture and SSH need. RootForge's USB code is adb/fastboot/EDL only, so nothing there was reusable. |

---

## 1. Target devices — how they actually work

### 1.1 WiFi Pineapple Tetra (confirmed target, 6th-gen API) — owned by VictorSuite

**What it is.** A portable wireless auditing appliance. On a typical management network it exposes an access point / management IP commonly documented as **`172.16.42.1`**, with the web UI / API on **port `1471`**. SSH to the device is also commonly available (exact port/user defaults may vary by firmware; the companion must not assume them).

**API shape (verified against Hak5 6th-gen NANO/TETRA docs).**  
Unlike older monolithic UIs, the backend is decoupled. Client requests are **HTTP POSTs to `/api/`** with a JSON body.

Required keys:

| Key | Role |
|---|---|
| First key must be either `system` **or** `module` | `system` = core (login/setup/notifications, etc.). `module` = value is the module name (built-in or user module), e.g. `"module": "RandomRoll"`. |
| `action` | The action to perform, e.g. `"listNotifications"`, `"addNotification"`. |
| Other keys | Optional, module/action-specific. |

Documented examples (Hak5):

```json
{"system": "notifications", "action": "listNotifications"}
```

```json
{
  "system": "notifications",
  "action": "addNotification",
  "message": "Hello World!"
}
```

**Auth (verified).** Two models exist on 6th-gen:

1. **Browser session style (awkward for apps):** `PHPSESSID` cookie + `X-XSRF-TOKEN` header that must match the session’s XSRF token. Hak5 themselves describe this as clumsy for programmatic clients.
2. **API tokens (preferred for a companion):** generate a token via the **API Tokens** module on the Pineapple (shipped with **no** valid tokens by default). Then include `"apiToken": "<token>"` in the JSON body of each request. Invalid token → error / not routed.

Sources (public Hak5 docs; do not invent beyond these):

- [Module API — Introduction](https://documentation.hak5.org/wifi-pineapple-6th-gen-nano-tetra/development/wifi-pineapple-nano-tetra-module-api-introduction)
- [Module API — Authentication](https://documentation.hak5.org/wifi-pineapple-6th-gen-nano-tetra/development/wifi-pineapple-nano-tetra-module-api-authentication)
- [Creating modules](https://documentation.hak5.org/wifi-pineapple-6th-gen-nano-tetra/development/creating-wifi-pineapple-nano-tetra-modules) (modules live under `/pineapple/modules/`, expose actions via `module.php`)

**What this means for VictorSuite.** A mobile companion should:

1. Discover reachability of `http://172.16.42.1:1471/` (and allow manual IP override).
2. Store an **API token** (and optionally SSH credentials) in encrypted prefs — same pattern as `PluginConfigStore` / `EncryptedSharedPreferences`.
3. Speak the POST `/api/` JSON protocol via OkHttp.
4. Treat **module names and action names for “status”, “list modules”, “run script” as firmware-specific.** Many useful actions are **not** listed in the short public intro pages. **Do not invent endpoint names.** Because the companion supports every Tetra firmware (D1), it ships a list of *candidate* `(module|system, action)` pairs and **confirms each one at runtime against the connected device** before showing it in the UI. During development, candidates are checked against real firmware builds (Victorious's unit first, then others) and stay marked **“to be confirmed against a real device/firmware version”** until they are.

**SSH (secondary path).** SSH is useful for status scripts, package ops, or when the web API is insufficient. Exact shell layout, host key, and default credentials are **not** assumed here — confirm on device. Prefer key-based auth stored in encrypted prefs; never hardcode passwords in the APK.

**USB tether (deferred, per D2).** Putting the phone on the Pineapple's management network over USB is **not** part of Phase 1. If it is picked up later, it is built in **VictorSuite** (D4). How the Tetra presents itself over USB is unverified and would need testing on the real device first.

**Firmware: support all versions, detect at runtime (D1).** The Tetra is one hardware model, but module names, action names and response fields can differ between firmware releases. Rather than pinning one version, the companion identifies what is running when it connects and only exposes actions it has confirmed on that device (§3.5). Unknown or very old/new firmware gets a reduced, read-only-first experience instead of errors. Mark 7 and newer Pineapples use a different REST API (`POST /api/login` then Bearer token) and are **out of scope**.

### 1.2 Plunder Bug — owned by VictorSuite (D4)

**What it is (verified).** A pocket-sized **LAN tap**: two RJ45 ports go inline on a link; a **USB-C** port connects to a capture host. The host sees a new USB Ethernet NIC (documented as **ASIX AX88772C**). Traffic between the two Ethernet ports is **mirrored** to the USB tap for tools like Wireshark / `tcpdump`.

Source: [Tapping an Ethernet link](https://documentation.hak5.org/plunder-bug/getting-started/master).

**Modes (verified).** By default the USB tap can be **active/unmuted** (host can also transmit onto the LAN). Hak5 documents switching to **passive/muted** so the host only receives the mirror and cannot transmit downstream — desirable for pure observation. Mode switching is done with **OS-specific mute scripts** on the host, not via a device API.

Source: [About Mode Switching](https://documentation.hak5.org/plunder-bug/active-and-passive-modes/about-mode-switching).

**Critical limitation — no control API.** The Plunder Bug has **no** REST/SSH/“modules” surface like the Pineapple. It is hardware that presents a network interface. A companion **cannot** “command” the Bug. Realistic VictorSuite roles:

| Realistic | Not realistic |
|---|---|
| Detect the USB Ethernet interface when plugged in | Remote C2 of the Bug |
| Prefer muted/passive mode (run mute script if available on Termux/Android) | “List modules” / “run payload” on the Bug |
| Start/stop `tcpdump -i <iface> -w …` (or similar) on the **phone / Termux host** | Claiming PoE pass-through or gigabit (Bug is documented as 10/100-class tap; PoE behavior is environment-specific — confirm) |
| Browse / summarize saved pcaps in-app or via Termux tools | Inventing a Plunder Bug HTTP API |

**Where it lives (D4).** Plunder Bug support is built in **VictorSuite** (phases H2 and H3 in §2.0). *Earlier text placed it in RootForge under D3; that split is superseded.* The Bug needs no USB permission prompt of its own when the kernel's ASIX driver claims it: it appears as a network interface, and capture is a root `tcpdump` on that interface. A userspace ASIX driver over the USB host API is a later fallback for phones whose kernel lacks the driver.

**Android caveat (still applies).** USB host Ethernet plus `tcpdump` on Android is **harder** than on a laptop. It depends on kernel support, USB host permission, whether the ASIX driver is present, and whether capture needs root. H3 must be validated on Victorious's phone. If the phone cannot claim the NIC, VictorSuite falls back to "guide the user / drive capture on a linked Linux host" instead of pretending capture works.

---

## 2. Phased plan

### 2.0 Hak5 hub phases (D4, 2026-12-18)

These phases replace the RootForge parts of Phases 1 and 3 below. Phases 1, 2 and 4 stay as written for the Pineapple.

| Phase | What ships | Status |
|---|---|---|
| **H1** | One Hak5 screen listing all four devices from `Hak5DeviceRegistry`, sharing the existing gate (`Hak5AuthGate`) and audit log (`Hak5AuditLog`). Pineapple row is live; the others say which phase brings them. The RootForge handoff tile and `RootForgeHandoff` are removed. | ✅ shipped (#172) |
| **H2** | USB Ethernet detection: a Check button lists `/sys/class/net` interfaces whose `device` link is on USB, reads the USB `idVendor`/`idProduct`, and labels each one. An address in 172.16.84.0/24 reads as likely LAN Turtle; ASIX 0b95:772b (AX88772B/C, Hak5's documented Plunder Bug chip) reads as likely Plunder Bug; anything else is plain USB Ethernet. Read-only, no root. Which chip the LAN Turtle shows the phone is unconfirmed, so it is matched by address. Needs a phone test. | ✅ shipped (#173) |
| **H3** | Plunder Bug capture: after Check finds the tap, Start (with a confirm) runs root `tcpdump -i <if> -n -U -s 0 -w ~/captures/plunderbug-<UTC time>-<if>.pcap`; Stop sends SIGINT and hands the file to the app user. Caps: 200 MB or 60 minutes, and it stops when the screen closes. Files are listed with a Save copy action (Storage Access Framework). **Not muted:** Hak5's mute script is unverified on Android, so the confirm warns that Android may send its own traffic out of the tap. Needs tcpdump (Termux `pkg install tcpdump` or the ROM's) and root; needs a phone test. | ✅ shipped (#174) |
| **H4** | LAN Turtle status over SSH (JSch, `root@172.16.84.1`), read-only: a fixed list of commands (system, uptime, addresses, and the module folder `/etc/turtle/modules`, path unconfirmed), no free-form command field. Host key is trusted on first use only after the user confirms its fingerprint, and before any password is sent; a changed key stops the connection. The password is typed each time and not saved. Starting modules is not built. Needs a test against a real Turtle. | ✅ shipped (#175) |
| **H5** | Packet Squirrel Mark II: read-only SSH status (`root@172.16.32.1:22`: system, uptime, addresses, storage) through the same client, trust-on-first-use and fixed-command rules as H4, plus a button that opens its own web UI (`http://172.16.32.1:1471`) in the browser. Per Hak5's docs both run in Arming and Configuration mode and are reached from the Target Ethernet port. Payloads are not touched. Needs a test against a real Squirrel. | ✅ this PR |
| later | Userspace ASIX driver over the USB host API, for phones whose kernel has no ASIX driver. | not scheduled |

Device defaults are the vendor's documented addresses and stay user-editable. Nothing in H2–H5 auto-runs anything; the safety rules in §4 apply to every device.

### Phase 1 — Discovery + connection / status screen  ✅ SHIPPED (PR #22)

**Goal.** In VictorSuite, find the Tetra over **Wi-Fi/LAN only** (D2), show "reachable / not reachable," and open a connection settings sheet. No offensive actions. No USB.

**What gets built (plan-level):**

- In-app **Hak5 Companion** entry (drawer / tools screen) behind the **authorized-use gate** (§4).
- Reachability check: HTTP GET/HEAD or light POST to `http://<host>:1471/` (default `172.16.42.1`), with manual IP/hostname field and timeout.
- Optional mDNS / ARP / “scan known management subnets” — **nice-to-have**; default is manual IP + last-known-good. Do not scan arbitrary networks without the gate and a clear warning.
- Status UI: online/offline, last checked time, detected firmware/API version (or “unknown firmware — limited mode”).
- **Firmware detection + capability probe on connect** (see §3.5): identify the firmware, build the per-device capability map, cache it, and show only confirmed actions.
- Token / SSH credential fields stored via encrypted prefs (reuse `PluginConfigStore` patterns or a sibling `Hak5ConfigStore`).
- ~~A "Plunder Bug (RootForge)" tile that only deep-links to RootForge.~~ Replaced in H1 by the device list (D4).

**How it’s tested:**

- Unit-test URL builders and timeout handling with mocked OkHttp.
- Capability-probe tests against recorded responses from more than one firmware build (plus a synthetic “unknown firmware” fixture) to prove graceful degradation.
- Manual: phone on Pineapple AP / LAN; wrong IP shows clear failure; correct IP shows online.
- ~~Manual: RootForge not installed → handoff tile offers sideload.~~ Removed in H1 (D4).

**Rough dependencies:** OkHttp (already present); Android network permission already typical for Termux. No USB permission in VictorSuite.

---

### Phase 2 — Pineapple authenticated session, status, modules/scripts, command log  ✅ SHIPPED (branch `feature/hak5-companion-phase2`)

> **Delivered 2026-10-17.** Authenticated apiToken session (`PineappleSession`), live status view (`DeviceStatus`), runtime module/script discovery (`PineappleModuleLister`, no hardcoded list), per-action confirmation before any execution (`PineappleActionRunner` + `Hak5ActionConfirm`), and a persistent, redacted command log (`Hak5CommandLog` + `Hak5CommandLogActivity`). Decisions on the open questions: **(1)** module automation depth = runtime discovery + single manual action per tap, each gated (no chaining/auto-run); **(2)** **apiToken only** — SSH stays deferred (no JSch/sshj dependency added). Transport defaults to cleartext HTTP (what the device serves at `:1471`) with an in-UI warning. Details in `docs/HAK5_COMPANION_PHASE2.md`.


**Goal.** Hold an authenticated API session (API token preferred), show read-only status, list modules, run **explicitly confirmed** common module actions / scripts, and append every call to a persistent command log.

**What gets built (plan-level):**

- `PineappleClient` (OkHttp): POST `/api/` JSON with `apiToken`; map errors to human messages.
- Token setup UX: “paste token from API Tokens module” (and optional helper text that tokens are created **on the Pineapple**, not by inventing endpoints in-app).
- **Candidate list + runtime confirmation** of `(system|module, action)` pairs: shipped as candidates, shown only after the capability probe confirms them on the connected firmware. Candidates to **probe / confirm** (not asserted as real until verified):
  - notifications list / add (documented examples exist)
  - listing installed modules — **to be confirmed against a real device/firmware version**
  - dashboard / system status fields — **to be confirmed…**
  - starting/stopping specific named modules or scripts — **to be confirmed…**; each run requires per-action confirmation (§4)
- Script runner path: either API actions that exec scripts **if confirmed**, or SSH-exec of user-supplied script paths under a sandboxed prefix — prefer API when possible.
- **Persistent command / audit log** (JSONL, same spirit as `PluginLogger`): timestamp, device id, request summary (module/system + action), success/fail, user confirmation id. Never log full secrets (redact `apiToken`).

**How it’s tested:**

- Mock server fixtures replaying real captured JSON from Victorious's Tetra (golden files in `docs/` or test assets — no secrets).
- Manual matrix: valid token, invalid token, offline, module missing.
- Audit log survives process death; exportable for review.

**Rough dependencies:** Phase 1; EncryptedSharedPreferences; optional JSch/sshj **only if** SSH path is approved (new dependency — call out in implementation PR). Prefer keeping SSH optional.

---

### Phase 3 — Plunder Bug capture + pcap viewing (now VictorSuite H2–H3, per D4)

> **Superseded location.** The steps below were written for RootForge under D3. Under D4 they are built in VictorSuite as H2 and H3 (§2.0); read "RootForge" below as "VictorSuite".

**Goal.** In **RootForge** (D3): when a Plunder Bug USB NIC is present (or the user points at an interface name), start/stop capture and review pcaps. **No** Bug C2. VictorSuite's only part is the deep-link handoff.

**What gets built (plan-level):**

- RootForge USB permission flow + interface picker (from `/sys/class/net` / `ip link`, or a Termux helper if RootForge shells out to Termux).
- Mute/unmute helper: ship or document the Hak5 mute approach adapted for Android/Termux **if feasible**; otherwise instruct “prefer muted mode from a companion Linux host.”
- Capture control UI in RootForge: start → `tcpdump -i … -w <capture dir>/….pcap` (exact flags and storage location TBD); stop; show file size / duration.
- Simple pcap list + open-with Termux packet tools or export via Storage Access Framework.
- Big warning that unmuted mode can inject traffic onto the tapped LAN.

**How it’s tested:**

- On a device with USB host + ASIX support: plug Bug, see iface, capture loopback-style test traffic, open pcap.
- On unsupported phones: graceful “capture not available here; use linked host” messaging — no fake success.

**Rough dependencies:** RootForge app (`ai.rootforge.os`) and its USB stack; a `tcpdump` binary (user-installed, or via Termux); possibly root; the shared suite deep-link handoff from `SUITE_PLAN.md`. Work happens in the `rootforge-os` repo; this doc only records the plan.

### Later enhancement — USB tether to the Pineapple (deferred, per D2)

Not scheduled. If Victorious wants it later, it is built in **VictorSuite** (D4). It must first be checked on the real Tetra that USB tether gives a usable management interface on Android. VictorSuite would keep talking HTTP to whatever address the tether exposes.

---

### Phase 4 — Cross-cutting safety layer

**Goal.** Safety is not a bolt-on at the end — Phases 1–3 all call into this layer. Listed last because it is **cross-cutting**, but it ships **with** Phase 1 at minimum.

**What gets built (plan-level):**

- One-time (or per-profile) **Authorized Use** acknowledgment: explicit text that the user owns the network/device or has **written permission** to test it. Mirror the plugin framework’s `acknowledgeAuthorizedUse` → then enable pattern.
- Per-action confirmation dialogs for anything that **changes state** on the Pineapple or starts a capture (especially unmuted / active tap).
- Severity tags on actions: `read-only` / `config` / `potentially-invasive`. Invasive actions never batch-run without individual confirms. **Never** auto-chain “recon → attack” modules.
- Audit log UI (filter, export, clear-with-confirm).
- Kill-switch: disable companion / revoke stored tokens from Settings.
- Copy that this is for **authorized testing only**; misuse is on the operator.

**How it’s tested:**

- Automated tests that invasive actions refuse without acknowledgment + confirmation.
- Manual review of every new module action mapped to a severity before merge.

**Rough dependencies:** `PluginRegistry`-style gate patterns; `PluginLogger`-style JSONL; Settings screen.

---

## 3. Architecture fit inside a Termux fork

### 3.1 Where the companion lives

**Split per D3 (superseded by D4: VictorSuite now owns every row below; RootForge keeps no Hak5 work):**

| App | Owns |
|---|---|
| **VictorSuite** (`com.termux`, `targetSdk` 28) | Pineapple Tetra companion over Wi-Fi/LAN HTTP: discovery, token auth, status, allowlisted modules/scripts, safety gate, audit log. |
| **RootForge** (`ai.rootforge.os`, modern `targetSdk`) | Everything USB: Plunder Bug detection, capture, pcap viewing; any future Pineapple USB tether. |

**Handoff / deep link.** VictorSuite shows a "Plunder Bug capture (RootForge)" entry that launches RootForge's capture screen through the suite deep-link / "Open in RootForge" mechanism already planned in `docs/SUITE_PLAN.md`. If RootForge is not installed, VictorSuite offers the sideload instead. RootForge can link back to VictorSuite's Pineapple screen the same way. No shared `sharedUserId`; each app keeps its own audit log, with the same JSONL format so both can be exported side by side.

**VictorSuite side (recommended):** first-party **in-app screens** under something like `com.termux.zerocore.hak5` (or `…companion.hak5`), launched from the existing tools / drawer UX, the same pattern as other VictorSuite suite features. Reasons:

- Needs Android UI, encrypted prefs, and OkHttp without fighting Termux `$PREFIX` packaging.
- Can still shell out to Termux for an optional SSH client via existing process APIs or `RUN_COMMAND`.
- Keeps the authorized-use gate next to the plugin gate Victorious already has.

**Secondary (optional later):** a Termux-side `hak5-companion` script package for power users who prefer CLI — driven by the app or standalone. Not required for Phase 1.

**Not recommended as the only surface:** a pure “plugin manifest entry” that only launches an opaque binary. Plugins are tool-agnostic infrastructure (`PLUGINS.md`); the Pineapple client is first-party product logic with strong safety UX.

### 3.2 How it talks to devices

| Path | Use |
|---|---|
| **HTTP (OkHttp)** | Primary for Pineapple POST `/api/` + `apiToken`. Cleartext HTTP to a link-local management IP is expected on the Pineapple AP; document cleartext use and prefer staying on the management network only. |
| **SSH** | Optional admin / script path; confirm before adding a crypto SSH dependency. |
| **USB NIC** | VictorSuite (D4): Plunder Bug and LAN Turtle appear as network interfaces under `/sys/class/net`. |
| **SSH** (devices) | VictorSuite (D4): JSch to the LAN Turtle and Packet Squirrel. |
| **RUN_COMMAND / Termux process** | Optional `ssh` CLI or helper scripts on the VictorSuite side, if packages are installed. |

### 3.3 Reuse of existing VictorSuite / Termux pieces

- **OkHttp 4.9.3** — already in `app/build.gradle`.
- **`androidx.security:security-crypto`** — already used by `PluginConfigStore`.
- **`PluginLogger` / authorized-use gate** — pattern to copy or share for Hak5 acknowledgments and audit JSONL.
- **`RunCommandService` / `RUN_COMMAND`** — for optional Termux-side helpers (e.g. SSH) without reinventing process launching.
- **Suite deep link / "Open in RootForge"** (`docs/SUITE_PLAN.md`) — for the Plunder Bug handoff.
- **Package `com.termux`, `targetSdk` 28, `minSdk` 23** (`gradle.properties`) — keep companion code compatible. Do not raise `targetSdk` in this feature (see `SUITE_PLAN.md`: Termux exec / `$PREFIX` constraints). Anything needing a modern target (USB) goes to RootForge.

### 3.4 Suggested module sketch (documentation only — not code in this PR)

```
VictorSuite
  UI (CompanionActivity / fragments)
    → Hak5AuthGate (ack + confirm)
    → PineappleClient (OkHttp /api/, Wi-Fi/LAN)
    → Hak5AuditLog (JSONL)
    → Hak5ConfigStore (EncryptedSharedPreferences)
    → Hak5DeviceRegistry (every device; H1)
    → UsbNicWatcher (/sys/class/net; H2)
    → CaptureController (root tcpdump; H3)
    → SshTransport (JSch; H4, H5)
```

No feature classes are added in this PR.

### 3.5 Firmware compatibility (all Tetra firmware, detected at runtime)

Goal: one companion that works with whatever firmware the Tetra is running, without a hardcoded version.

Approach on every connect (Phase 1, reused in Phase 2):

1. **Confirm the API shape.** Send a documented, harmless 6th-gen call (e.g. `{"system":"notifications","action":"listNotifications"}` with `apiToken`). A JSON reply means the `/api/` + token model is present. No usable reply → show “not a supported Tetra API / check token” and stop.
2. **Identify the firmware.** Read a firmware/version string from the device. *Which* API action or on-device file exposes it is **to be confirmed against real firmware builds**; candidates are tried in order (API first, read-only SSH second if SSH is enabled), and the first that works is recorded. If none works, the firmware is labelled “unknown”.
3. **Probe capabilities.** For each candidate `(module|system, action)` the companion knows about, check it safely: read-only actions may be called; state-changing actions are **never** fired as a probe. Their presence is checked by non-invasive means only (for example, whether the module appears in a module listing, once that listing action is confirmed). The result is a per-device **capability map**.
4. **Cache by device + firmware.** Store the map keyed by device id + firmware string; re-probe when the firmware string changes or on manual “re-check”.
5. **Degrade gracefully.**
   - Known firmware: full confirmed feature set.
   - Unknown, older or newer firmware: read-only status plus only the actions confirmed in step 3; unconfirmed actions are hidden or greyed out with “not available on this firmware”.
   - Unexpected response shapes are parsed leniently (ignore unknown fields, treat missing fields as “unknown”), never crash.
6. **Log it.** The detected firmware string and capability map are written to the audit log at each connect, so behaviour differences between firmware versions can be traced.

Implementation note: module/action names must be validated at runtime against the connected device. A shipped name that has not been confirmed on the running firmware is never presented as available and never sent as a state-changing request.

---

## 4. Safety and ethics (prominent)

**Authorized use only.** This companion is for networks and devices Victorious owns or has **written permission** to test. Unauthorized interception or offensive wireless activity is illegal and out of scope.

**Required product rules:**

1. **One-time explicit gate** before the companion unlocks (one gate in VictorSuite covers every Hak5 device, D4): wording along the lines of *“I own this network/device or have written permission to test it.”* Stored acknowledgment; companion features stay locked until set. Same spirit as `acknowledgeAuthorizedUse` in the plugin framework.
2. **Big, clear warnings** before anything invasive (module start that affects clients, unmuted tap, SSH as root, etc.).
3. **Never auto-attack.** No “run playbook,” no silent chaining of offensive Pineapple modules, no background recon. Every state-changing or potentially invasive action needs **explicit per-action confirmation**.
4. **Persistent command / audit log** of API calls and capture start/stop (secrets redacted).
5. **Default to least privilege:** prefer read-only status; prefer muted Plunder Bug mode; prefer API tokens scoped by the operator on the device.
6. **No bundling of third-party attack payloads** in the APK. Modules live on the Pineapple; capture tools are user-installed Termux packages.

If a future PR tries to add auto-run offense, it should be rejected against this document.

---

## 5. Open questions for Victorious

Answered on 2026-10-15 and moved to **Decisions**: hardware (Tetra), firmware (support all Tetra firmware versions, detect at runtime), Phase 1 connectivity (Wi-Fi/LAN only), app split (VictorSuite = Pineapple HTTP, RootForge = USB/Plunder Bug).

Still open:

1. How deep should **module automation** go in v1: read-only status plus a small allowlist of confirmed actions, or a generic "pick any module/action" console (still with per-action confirm)?
2. **API token only**, or also first-class **SSH** in Phase 2?
3. Which **must-have modules/scripts** on your Tetra should we probe first (the ones you use day-to-day)?
4. Where should the **audit log** live long-term: app-private storage only, or also exportable to Termux `$HOME` for review?
5. **Drawer placement** in VictorSuite: under existing **Tools**, a new **Hak5** section, or behind the plugin browser?
6. Are you OK with **cleartext HTTP** to `172.16.42.1:1471` on the management network (as Hak5 documents), with a warning, or do you want a TLS / SSH-only policy?
7. For the Plunder Bug (now in VictorSuite): is capture **on the phone itself** required, or is a **linked Linux host** fallback acceptable if the phone lacks ASIX/USB-host support or root?
8. Do you want the **USB tether** enhancement scheduled at all, or parked indefinitely?

---

## 6. Assumptions and honesty flags

| Claim | Status |
|---|---|
| Pineapple management IP often `172.16.42.1:1471` | Documented by Hak5 for 6th-gen; still confirm on your unit |
| POST `/api/` with `system`/`module` + `action` | Verified in Hak5 NANO/TETRA docs |
| `apiToken` in JSON body | Verified; tokens created via API Tokens module; none shipped by default |
| Specific module/action names for “list modules”, “run script X” | **Unconfirmed**; confirmed per device at runtime, never invented or hardcoded blindly |
| Hardware is a Tetra | **Confirmed by Victorious** (D1) |
| Firmware version | **Not pinned by design**: all Tetra firmware supported, detected at runtime (D1, §3.5) |
| Which API action / file reports the firmware version | **To be confirmed against real firmware builds** |
| Mark 7 API | Different; **out of scope** |
| Plunder Bug has no control API | Verified by product behavior / docs — companion = capture host UX |
| Plunder Bug USB NIC = ASIX AX88772C | Documented by Hak5; Android driver support varies |
| Mute scripts work identically under Termux | **Uncertain** — validate Phase 3 |
| Raising `targetSdk` for USB | **Not needed**: USB work lives in RootForge (D3) |
| Pineapple USB tether works on Android | **Unverified**, deferred (D2) |

---

## 7. Out of scope for this planning PR

- Any Java/Kotlin feature implementation, layouts, or Gradle dependency bumps beyond what already exists.
- Bundling Hak5 firmware, modules, or attack scripts.
- Support for unrelated Hak5 products (Key Croc, Rubber Ducky, etc.) unless Victorious expands scope later.
- Merging this branch — review only.

---

## 8. Suggested acceptance criteria for a future implementation PR

- [ ] Authorized-use gate blocks all companion actions until acknowledged.
- [ ] Pineapple reachability + token auth work against Victorious's real Tetra (or documented mock).
- [ ] Firmware is detected on connect; only actions confirmed on the running firmware are exposed; unknown firmware degrades to limited mode without crashing.
- [ ] Every invasive action requires a separate confirm; none auto-fire.
- [ ] Audit log records actions with redacted secrets.
- [ ] VictorSuite has no USB code; Plunder Bug tile deep-links to RootForge (or offers sideload).
- [ ] (RootForge PR) Plunder Bug UI never claims C2; capture path degrades honestly on unsupported hardware.
- [ ] `targetSdk` remains 28; no Termux exec regressions.

---

*End of plan. Comments welcome on the PR.*

# Shell broker — P0 device verification runbook

Companion to the P0 list in [FLEET_REMAINING_WORK.md](FLEET_REMAINING_WORK.md). Nothing below has been run yet. Every row starts as **NOT RUN**; fill in evidence from a physical device.

## What JVM tests already cover (logic only, fake process factory)

`app/src/test/java/com/termux/victor/shellbroker/ShellBrokerTest.kt`, `ShellExecApprovalTest.kt`. These do not prove Binder, real UIDs, or a real shell.

| P0 item | JVM test(s) | Still needs a device |
|---|---|---|
| Untrusted UID / wrong cert / missing scope refused | `unknownWrongCertAmbiguousAndMissingScopeAreRefusedBeforeAsking` | Real Binder calling UID and PackageManager signing cert |
| Revoked permission | `callerCapabilityProbeDoesNotInferScopesOrIgnoreRevocation`, `revokingTheCallerEndsTheLiveShellAtOnceAndBlocksFurtherInput` | Revocation from the real settings screen |
| Broker off / old broker | `offByDefault`, `switchingBrokerOffOrDroppingScopeEndsSessions`, `olderCallerApiOrLegacyDowngradeIsRefused...` | A genuinely older installed build |
| Denied / expired on-device approval | `deniedNeverStartsAProcess`, `approvalTimeoutExpires`, `ownerDeclinesNothingRunsAndTheErrorIsConfirmationRequired` | The real approval Activity, shown over the lock screen/other apps |
| stdout/stderr/exit code | `oneShotReportsStdoutStderrAndRealExitStatus` (fake process) | Real shell, real nonzero exit |
| Cleanup / cancellation | `explicitCloseKillsTheRunningProcess...`, `oneShotOutputIsBoundedAndTheProcessKilled` | No orphan processes (`ps`) |
| Binder lifecycle (several requests, process restart, disconnect/unpair) | `capacityIsBounded` only | **Not covered at all** |

## Device runbook

Prerequisites: a physical Android device, VictorSuite installed from a signed build, the real signed DroidCommand-AI APK, and the fleet CLI. Note: `victor-fleet` is **not in this repository**. It lives with the DroidCommand-AI / VictorLinux side, so confirm its exact subcommands there before running (this doc only repeats the names from the tracker: `doctor`, `exec`).

Record for each step: app versions, device model and Android version, signing SHA-256 of both APKs, and sanitized output.

| # | Step | Expected | Result |
|---|---|---|---|
| 1 | Fresh install. Open broker settings. Broker defaults to off. | Capability probe reports all three flags false | NOT RUN |
| 2 | Enable broker. Pair DroidCommand-AI. Grant Terminal and One-shot only. Leave root off. | `terminal_authorized` and `oneshot_authorized` true, `root_authorized` false | NOT RUN |
| 3 | `victor-fleet doctor` | Reports the live capabilities from step 2 | NOT RUN |
| 4 | `victor-fleet exec` with a harmless command, approve on device | stdout returned, exit 0 | NOT RUN |
| 5 | `exec` of a command that writes stderr and exits 3 | stderr captured, exit code 3 | NOT RUN |
| 6 | Deny the on-device prompt | Error is confirmation-required, nothing ran | NOT RUN |
| 7 | Ignore the prompt until it times out | Request expires, nothing ran | NOT RUN |
| 8 | Revoke Terminal scope while a session is live | Session ends, further input refused | NOT RUN |
| 9 | Turn the broker off, then run `exec` | Refused, no fallback to another path | NOT RUN |
| 10 | Install a re-signed DroidCommand build (different cert, same package) | Refused as untrusted | NOT RUN |
| 11 | Disconnect the phone / disable the remote-shell switch, then `exec` | Clean failure, no hang | NOT RUN |
| 12 | Binder lifecycle: 10+ sequential requests; force-stop VictorSuite mid-request; force-stop DroidCommand; unpair during a session | No leaked shell processes (`ps`), next request works, unpair kills the session | NOT RUN |
| 13 | Ask for a root/privileged shell with root off | Refused | NOT RUN |

Per `FLEET_REMAINING_WORK.md`, attach the sanitized evidence to the relevant PR or issue. Do not claim "verified" from CI or JVM tests alone.

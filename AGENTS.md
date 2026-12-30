# Agent guidance

Rules for any coding agent (Codex, ChatGPT, Claude, Cursor and others) working in this repo.

## Standing documentation rule

Whenever you add a feature, add new code, or merge a PR that changes behavior in this repo, you MUST:

1. Update this repo's README to mirror the change, so a reader knows what the project does now.
2. Record the change for the Fleet Guide handbook (the offline fleet to-do manual maintained by the Fleet Guide bot), so the handbook stays current.

Shared fleet standard: [victorious-fleet CLAUDE.md](https://github.com/Victorious93/victorious-fleet/blob/main/CLAUDE.md) and [fleet-manifest ROADMAP.md](https://github.com/Victorious93/fleet-manifest/blob/main/ROADMAP.md).

## Open tasks

Concrete work an agent can pick up. Re-check the default branch, open pull requests, and these sources before starting, because another agent may already be on the item.

- Open issue #49 On-device confirm flow for destructive remote ops and config.import apply

## Fleet rules for coding agents

- Attribute every file, commit, pull request, issue, and release note to Victorious <Victorious93@users.noreply.github.com>. Do not put a personal name in any repository file or public artifact.
- Use the dark neon theme: background `#0B0F1A`, cyan `#00E5FF`, magenta `#FF2BD6`. Do not use white backgrounds. Keep user-facing text in English.
- Work on a branch and open a pull request. Squash-merge only when every CI check is green and the pull request is mergeable, not a draft, and has no conflicts. If the repository has no CI checks, a docs-only pull request may merge.
- Whenever a feature is added, new code is added, or a pull request is merged, update this repo's README to mirror the change, and record the change for the Fleet Guide handbook.
- Keep fleet apps standalone. Cross-app integration stays optional.
- Never commit secrets.

## Report-back format

- What changed
- Files touched
- Pull request link
- CI result actually observed
- Merged, or still open and why
- What was tested, and what was not tested
- Claims labeled [Certain], [Likely], or [Guessing]

## Changelog

Newest first. One line per behavior change.

- 2026-12-30: Fleet Guide update — no change you can see yet. Remote PC groundwork (R8): `PcProfileBusy` is the per-profile `busy` lock of the future enroll service. Only one enroll or revoke edit of a PC's `authorized_keys` may run per profile at a time; a second request for the same profile is answered `busy` instead of waiting, other profiles are not affected, and the lock is released even if the edit throws. Nothing calls it; JVM tests only (6, run standalone with kotlinc, not through Gradle); not run on a phone. README: no user-visible change.
- 2026-12-30: Fleet Guide update — no change you can see yet. Remote PC groundwork (R8): `PcAuthorizedKeys` holds the rule for editing the PC's `authorized_keys` when an app's key is enrolled or revoked. Only the line for that app's own `victorpc:` comment is replaced or removed; the owner's other keys and comments stay as they were, and anything odd (wrong comment, more than one key, a huge or binary file) is refused and the file is left alone. Nothing calls it; JVM tests only (14, run standalone with kotlinc, not through Gradle); not run on a phone. README: no user-visible change.
- 2026-12-30: Fleet Guide update — no change you can see yet. Remote PC groundwork (R8): `PcProfileRows` holds the rules for what the future PC profile provider returns to other apps. An app that is not a pinned fleet app is refused outright; a pinned app the user has not approved gets no rows and a `required` consent status; an approved one gets the 13 documented columns, oldest pairing first, with no token, key, password, socket path or proxy address. Nothing calls it; JVM tests only (11, run standalone with kotlinc, not through Gradle); not run on a phone. README: no user-visible change.
- 2026-12-30: Fleet Guide update — no change you can see yet. Remote PC groundwork (R8): `PcOpenRequest` checks one `OPEN_PC` request: profile id and mode (`terminal` or `sftp`) must be well formed, `mirror` is refused as `unsupported_mode`, an sftp start path is normalised and never climbs above `/`, a named caller must be a pinned app (one package, one pinned signer, same name as the system reports) with the open right or it gets `not_allowed`, then an unknown profile is `unknown_profile`; no caller name means VictorSuite shows its own confirm screen. Nothing calls it; JVM tests only (13, run standalone with kotlinc, not through Gradle); not run on a phone. README: no user-visible change.
- 2026-12-30 (hourly fleet build): Remote PC PR 5 (R5), slice 3: `PcDiscoveryState` holds the My PC list's state (found hosts once per host and port, profile record beats plain SSH record, cap 64; scan start, result and stop with late answers ignored and only private LAN IPv4 taken; reachability per host; rows in target order). 8 JVM tests in `PcDiscoveryStateTest`, compiled and run standalone with the Kotlin 2.0.21 compiler from Gradle's lib folder and JUnit 4.13.2 against the discovery, profile (data class only, the JSON store was left out) and payload sources; not run through Gradle (no dependency access here), so CI is the first Gradle run. Nothing calls it; no network code; not run on a phone. Fleet Guide handbook: no handbook file in this repo; the PR description carries the entry (no change you can see yet). README: no user-visible change.
- 2026-12-30: Tests only: `StudioProjectTest` (9 JUnit tests, `app/src/test/java/com/termux/victor/studio/`, no source change) pins the IDE file and task rules in `StudioProject`: paths outside the workspace and links are refused, new files take one plain name and never replace a file, read limits, save refuses a changed source and keeps the executable bit, the nearest Gradle wrapper inside the workspace is the project root, only the four fixed tasks start and none without the prefix shell. Compiled and run with plain `javac` and JUnit 4.13.2 (9 of 9 pass); not run through Gradle (no dependency access in this build sandbox), so CI is the first Gradle run. Fleet Guide handbook: no handbook file in this repo; the PR description carries the entry. README: no user-visible change.
- 2026-12-29: Fleet Guide update — no change you can see yet. Explain-this-in-the-terminal groundwork (AI-T1): `ExplainSession` holds one request for the tab it came from. The text is redacted, and an edit redacts it again and clears the review and any cloud consent. Consent is spent when the request is sent. Local is the default with no fallback to cloud. Switching tabs, cancelling or a failed reply drops the request, and a late reply is ignored. Nothing calls it and there is no model call; JVM tests only (13 new, 40 in the package, run standalone with kotlinc, not through Gradle); not run on a phone. README: no user-visible change.
- 2026-12-29: Fleet Guide update — no change you can see yet. Remote PC groundwork: `PcAgentSocketDir` plans how the ssh-agent socket folder is prepared (mode 0700, no symlinks, only a stale socket of this app is removed, anything else is refused). Nothing calls it; JVM tests only (13, run standalone with kotlinc, not through Gradle); not run on a phone. README: no user-visible change.
- 2026-12-27: Fleet Guide update — Project → New file creates source files. Complete suggests local keywords and identifiers. Java, Kotlin and Gradle files receive syntax colors.
- 2026-12-27: Fleet Guide update — Android IDE opens VictorSuite’s native editor, Gradle runner and voice tools. See docs/VICTORSUITE_IDE.md for prerequisites and device checks.

- 2026-12-27: Default colorful bash prompt. Root shells show `V-Suite@root` and end with `#`; non-root shells show `V-Suite@user` and end with `$`. The prompt also shows the last exit status, the shortened directory, and the git branch with `*` when dirty, in cyan `#00E5FF` and magenta `#FF2BD6`. Installed to `$PREFIX/etc/victorsuite/prompt.bash` and sourced from the end of `$PREFIX/etc/bash.bashrc`, so `~/.bashrc` can override it. Turn it off with `touch ~/.victorsuite/no-default-prompt` or `export VICTORSUITE_PROMPT=off`. Tests: `tests/prompt/test_vs_prompt.sh` and `PromptBootstrapTest`. Not device-tested.

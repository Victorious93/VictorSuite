# VictorSuite shell broker: caller-specific capabilities

The existing `IShellBroker.capabilities()` AIDL call now includes three booleans derived from Android Binder's **actual calling UID** and the owner's pinned-certificate trust records:

- `terminal_authorized` — the caller has a trusted certificate, the `TERMINAL` scope and the broker is enabled.
- `oneshot_authorized` — the caller has a trusted certificate, the `ONESHOT` scope and the broker is enabled.
- `root_authorized` — both ordinary scopes plus `PRIVILEGED`, with root explicitly enabled and actually available.

These fields **do not approve a session**. `open()` continues to revalidate caller UID, signing certificate, grants, binding, expiration and per-request on-device owner confirmation. Changes to trust are reflected on the next capability query.

DroidCommand-AI's new live fleet adapter requires these fields and fails closed if an older VictorSuite build does not provide them. To use the VictorLinux → DroidCommand → VictorSuite live terminal, update VictorSuite and explicitly grant the paired DroidCommand APK both Terminal and One-shot scopes through VictorSuite's broker controls.

No legacy Termux RUN_COMMAND permissions imply shell broker trust. No new root privileges are granted.

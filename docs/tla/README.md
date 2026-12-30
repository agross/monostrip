# Checking MonoStrip behavior

Run `./docs/tla/check.sh` from the repository root with JDK 21, the Android 35 platform, curl, unzip and shasum installed. The script verifies the TLC download, explores each finite state space, and replays the lock policy dump against production Kotlin. It uses the [same verified compiler and standard library](../../kotlin.sh) as the app and compiles only the replay driver and lock policy. No APK, generated resources or Shizuku dependencies are needed. A counterexample or a missing input fails CI.

| OpenSpec | Model | Bounds and checks |
| --- | --- | --- |
| [Notification icons](../../openspec/specs/notification-icons/spec.md) | [Icons](Icons.tla) | Three candidates from two user/package pairs and self. Capacity, deduplication, suppression and fallback. |
| [Notification icons](../../openspec/specs/notification-icons/spec.md) | [Placement](Placement.tla) | Coalesced layout requests, minute events and stale results across manual, locked and unlocked modes. |
| [Lock screen](../../openspec/specs/lock-screen/spec.md) | [LockPolicy](LockPolicy.tla) | Eight effective preferences, three visibilities, four channel and ranking values each, two importance classes. Hiding takes priority over redaction. |
| [Lock screen](../../openspec/specs/lock-screen/spec.md) | [Overlay](Overlay.tla) | Screen state, service connection, eligibility and pending refresh. A stable eligible unlock eventually displays the application row assuming fair refresh scheduling. |
| [Automatic tint](../../openspec/specs/automatic-tint/spec.md) | [Tint](Tint.tla) | Three readers, manual color and automatic pill mode. Four representative intervals. Checks exclusive sessions, event confirmation and polling notice lifetime. |

[Replay](Replay.kt) compares each LockPolicy decision with [LockVisibility.evaluate](../../src/de/therightstuff/monostrip/LockVisibility.kt). Device policy is folded into the effective preferences. Missing metadata and profile gating happen before evaluation. The other models check design properties independently of the Kotlin implementation. They abstract Android callbacks, pixel geometry and permission prompts. Use device checks for those behaviors.
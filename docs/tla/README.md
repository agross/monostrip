# Checking MonoStrip behavior

Run `./docs/tla/check.sh` from the repository root with the [Android build prerequisites](../../README.md#build), curl and shasum installed. The script verifies the TLC download, explores each finite state space and invokes `./gradlew replayLockPolicy`. Replay uses the debug unit test classpath to check the production Kotlin policy without packaging an APK. A counterexample or a missing input fails CI.

| OpenSpec | Model | Bounds and checks |
| --- | --- | --- |
| [App updates](../../openspec/specs/app-updates/spec.md) | [Updates](Updates.tla) | One in-flight check, persistent retry gate, cached offer and user-initiated download. Models verification and Android consent as distinct gates, not network or APK internals. |
| [Notification icons](../../openspec/specs/notification-icons/spec.md) | [Icons](Icons.tla) | Three candidates from two user/package pairs and self. Capacity, deduplication, suppression and fallback. |
| [Notification icons](../../openspec/specs/notification-icons/spec.md) | [Placement](Placement.tla) | Coalesced layout requests, minute events and stale results across manual, locked and unlocked modes. |
| [Lock screen](../../openspec/specs/lock-screen/spec.md) | [LockPolicy](LockPolicy.tla) | Eight effective preferences, three visibilities, four channel and ranking values each, two importance classes. Hiding takes priority over redaction. |
| [Lock screen](../../openspec/specs/lock-screen/spec.md) | [Overlay](Overlay.tla) | Screen state, service connection, eligibility and pending refresh. A stable eligible unlock eventually displays the application row assuming fair refresh scheduling. |
| [Automatic tint](../../openspec/specs/automatic-tint/spec.md) | [Tint](Tint.tla) | Three readers, manual color and automatic pill mode. Four representative intervals. Checks exclusive sessions, event confirmation and polling notice lifetime. |

[Replay](../../app/src/test/kotlin/Replay.kt) compares each LockPolicy decision with [LockVisibility.evaluate](../../app/src/main/kotlin/de/therightstuff/monostrip/LockVisibility.kt). Device policy is folded into the effective preferences. Missing metadata and profile gating happen before evaluation. The other models check design properties independently of the Kotlin implementation. They abstract Android callbacks, pixel geometry and permission prompts. Use device checks for those behaviors.
# MonoStrip

MonoStrip brings back monochrome notification icons on ColorOS without root. When ColorOS shows an app logo next to the clock, MonoStrip can recover the app’s original notification icon and draw it there instead. [Hide the native icons](#hide-the-native-status-bar-notification-icons) to avoid seeing both sets.

![The same five notifications on a OnePlus 15. ColorOS shows a weather app logo where MonoStrip shows 9°.](docs/monostrip.png)

Requires Android 15 (API 35) or later. Tested on OnePlus 15 CPH2747_17.0.2.301(EX01). MonoStrip uses a notification listener and a non-interactive overlay. It works offline and leaves notifications unchanged. MonoStrip can automatically match the status bar icon color using device logs, Shizuku or polling. Shizuku is optional.

Open MonoStrip and enable notification access and display over other apps if prompted. Android gives a notification listener broad access to notification contents. The listener uses icon data, package and user identity, and notification ranking and privacy metadata. No notification data is logged or persisted. Launcher package visibility lets Android load icons referenced by resource ID. The GitHub build stores release information separately from presentation preferences.

- **Below status bar** shows a dark strip. **Inside status bar** starts with a limit of three icons. Automatic positioning reserves space for the clock and camera. The space depends on the clock, system icons and display scale. Adjust **Portrait · from top** and **Landscape · from top** independently. Both landscape directions share one value. Inside defaults to 13 dp in portrait and 9 dp in landscape. Below defaults to 44 dp in both. On upgrade, a 13 dp offset becomes 9 dp in landscape only. Other offsets carry over unchanged.
- MonoStrip skips its own overlay alert, suspended and ambient notifications, and icons explicitly suppressed in the status bar. It excludes low-importance notifications when Android hides silent status icons.
- **Recovered icons only** excludes notifications without a usable original Oplus icon. Otherwise the app falls back to the standard small icon. Counters refer to notifications before grouping by app. For opaque tiles with a flat background and a distinct foreground, MonoStrip extracts and tints the glyph. Other icons keep their original alpha mask. Complex artwork can still appear as a solid shape.
- **Work profiles** can show a second icon for the same app while unlocked. Install MonoStrip in your personal profile. Android must deliver the work notification to its listener. No Shizuku or DUMP grant is needed. [Work profile troubleshooting](docs/work-profile-notifications.md) covers administrator restrictions and missing icons.
- **Show strip** hides the overlay without revoking access. Uninstall MonoStrip to remove its access. Both placements follow portrait and either landscape direction. When an app hides the status bar, the strip disappears and tint polling pauses. Both resume when the bar returns if icons still qualify. Android may hide overlays on sensitive screens. Native icons are still drawn by SystemUI.

## App updates

The **F-Droid build** has no internet permission or built-in updater. Use your F-Droid client to update it. See [F-Droid distribution](fdroid/README.md) for build and submission instructions.

The **GitHub build** includes an updater. Opening settings schedules one persisted daily job. Android may defer it for connectivity or battery limits. **Check for updates** joins any running check without changing the schedule. Automatic errors are silent; a last-known offer is not proof of freshness. GitHub retry deadlines survive restarts.

On first opening settings, allow notifications to receive **App updates**. A successful daily or manual check alerts you once while the same version remains available. Tap the notification to review the release in settings. Dismissing it silences repeats for that version. If the check finishes before you allow notifications, MonoStrip announces the update as soon as you grant permission and return to the app. You can still check and install updates with notifications disabled.

Only the updater uses `INTERNET`. `ACCESS_NETWORK_STATE` lets Android constrain the job to a connected network and `RECEIVE_BOOT_COMPLETED` lets Android persist it across reboots. The app requests the latest stable release from `api.github.com/repos/agross/monostrip/releases/latest` over HTTPS. Checks send a fixed client name, not notification data, app lists, settings, diagnostics or personal identifiers. GitHub sees normal connection details such as the source IP. The app caches the version, release notes, check status, verification failures and retry time locally. Notifications, lock-screen privacy and rendering never trigger checks.

**Download and install** requests installation access (`REQUEST_INSTALL_PACKAGES`) if needed. After granting access, tap again. MonoStrip downloads the checksum and APK from this project's GitHub release (including GitHub's release asset host). It checks SHA-256, package, signer, exact version and increasing version code before asking Android to confirm. Cancellation or failure requires a new user action. A successful upgrade keeps preferences. **Direct APK link** opens the GitHub download externally, not the in-app installer. If verification fails, check again; the direct link for that version is hidden.

## Permissions and access

For a manually positioned strip with a fixed icon color, enable only the first two entries. All other grants are optional and depend on the features you choose. Switching off a feature stops its work but leaves its grants in place.

| Access | When needed and why | Enable or revoke |
| --- | --- | --- |
| Notification access | Required to receive posted icons and ranking, detect removals and apply Android privacy rules. This access can expose message content. | Android Settings → Notification access → MonoStrip |
| Display over other apps (`SYSTEM_ALERT_WINDOW`) | Required to draw the non-interactive strip. MonoStrip checks this grant for both windows. | Android Settings → Display over other apps → MonoStrip |
| Accessibility service | Optional lock-screen window because ColorOS hides ordinary overlays there. MonoStrip requests no screen reading, gestures, screenshots or accessibility events. | Accessibility → Downloaded apps → MonoStrip lock screen |
| System diagnostics (`DUMP`) | Automatic positioning reads SystemUI view bounds. Polling for icon color reads the window appearance region. This grant allows broad system diagnostics. | ADB commands below |
| Usage access (`PACKAGE_USAGE_STATS`) | Automatic positioning only. Android checks this permission before returning SystemUI service diagnostics. It can expose app usage history. MonoStrip never queries usage history. | ADB commands below. On the tested build, the Usage access toggle alone was insufficient. |
| Device logs (`READ_LOGS`) | Device-log tint reader only. Broad access to system logs lets the app identify SystemUI appearance changes. Android may also require per-session consent. | ADB commands below and **Start log access**. **Stop log access** ends the session. |
| Shizuku (`moe.shizuku.manager.permission.API_V23`) | Shizuku tint reader only. Grants shell-level access to run a filtered log reader. | **Connect Shizuku** and approve in Shizuku. Revoke in Shizuku’s authorized apps. |
| Send notifications (`POST_NOTIFICATIONS`) | Polling for icon color only. The ongoing notice discloses polling and provides a stop action. The polling channel must also be enabled. | Android Settings → Apps → MonoStrip → Notifications |

Run only the commands for the features you want from an authorized ADB computer. The two positioning grants are independent of log access and Shizuku.

```sh
# Automatic left offset (both). Polling for tint needs only the first diagnostic grant.
adb shell pm grant de.therightstuff.monostrip android.permission.DUMP
adb shell pm grant de.therightstuff.monostrip android.permission.PACKAGE_USAGE_STATS

# Device-log tint only
adb shell pm grant de.therightstuff.monostrip android.permission.READ_LOGS
```

Replace `pm grant` with `pm revoke` to remove any of these grants. Reopen MonoStrip after changing permissions. Removing DUMP affects both automatic placement and tint polling. An unrestricted battery setting can help if ColorOS stops background services. It is optional.

The [manifest](app/AndroidManifest.xml) uses `BIND_NOTIFICATION_LISTENER_SERVICE` and `BIND_ACCESSIBILITY_SERVICE` to restrict who can bind to the services. The Shizuku provider requires callers to hold `INTERACT_ACROSS_USERS_FULL`. These are caller restrictions, with no grants needed by MonoStrip. Package visibility queries let MonoStrip find SystemUI and Shizuku and resolve icons from launchable apps.

## Automatic left offset

With **Placement → Automatic left offset** enabled (the default) and both positioning grants, an inside-status-bar strip follows the right edge of the visible clock or operator label. **Extra gap** defaults to 0 dp and can add up to 24 dp. With the background off, the first icon box starts at the measured edge plus this gap. The strip adds 4 dp between icons. Individual icons may have transparent margins. The dark background keeps its internal padding. A hidden clock frees its space. The lock-screen carrier and clock have their own measurement. On rotation MonoStrip discards old measurements and uses the manual offsets until new bounds arrive. Both placements keep the padded row clear of side navigation bars and camera cutouts at its height. Only whole icons that fit are shown. Saved offsets stay unchanged.

Placement has no polling timer. A background worker requests the SystemUI status bar and notification shade window controllers on activation, wake, lock transitions, relevant configuration, carrier and clock setting changes, or **Measure again**. While automatic placement is active and the screen is unlocked, each Android minute-change broadcast triggers one status-bar-only read after layout settles. This accounts for variable-width digits. The lock-screen measurement stays cached. Showing seconds does not trigger a read every second. Nearby changes are combined. Notification updates reuse the measured bounds. The diagnostic stream can contain unrelated UI details. MonoStrip retains only numeric geometry in memory and never logs or saves the stream.

Below the status bar, with missing grants, or when ColorOS returns an unfamiliar layout, the two manual left sliders apply. The view names are firmware-specific. Tap **Measure again** if a carrier or clock change does not produce a system event. The separate **Polling** tint source and existing keyguard wake checks are independent of placement.

## Appearance

Settings follow Android’s light or dark mode and system accent. The summary shows how many icons are on screen. Settings are grouped by status bar, lock screen, placement and icon color. The **Dark background** switch applies only to the strip. Use **Test light / dark status bar** to flip the status bar contrast, then tap it again to return to the system appearance.

## Lock screen

An optional accessibility overlay supports the awake lock screen. In MonoStrip, tap **Open accessibility settings** and choose **Downloaded apps → MonoStrip lock screen**. The service is optional. **Disable lock screen overlay** turns it off without changing other accessibility services. When disconnected, the lock screen strip stays hidden.

ColorOS hides the standard application overlay while locked. With the optional service connected, MonoStrip uses its accessibility window token to draw a separate non-touchable, non-focusable row of filtered icons. It removes that window on unlock and uses the ordinary application overlay again. The **Lock screen · manual left** slider sets a separate fallback offset, initially 101 dp to clear the carrier name at the tested screen scale. The unlocked offset and placement presets do not change it. Both modes share vertical position and size. Excess lock-screen icons are omitted to avoid the camera cutout. Adjust the lock-screen offset if the carrier label changes. The [service configuration](app/src/main/res/xml/lock_overlay.xml) requests no accessibility events, gesture control, screen retrieval, screenshot access or key filtering. Notification access and automatic color permissions remain separate.

For the prepared row, MonoStrip follows Android’s notification and private-content preferences, device policy, and the visibility exposed by each notification’s ranking and channel. It observes changes to the lock screen notification, private content and silent notification settings. The existing silent status bar, DND and app filters still apply. The master display switch must be on. Screen off and always-on display remain excluded.

Secret notifications, other profiles and notifications with missing ranking or channel data are excluded while locked. When redaction applies the strip uses the notification’s public version icon or a lock glyph. No private original icon is loaded for that entry. A change to unlocked state refreshes the normal list even when ColorOS omits the user-present broadcast. Tint polling remains paused on the lock screen.

This is an independent overlay. It cannot reproduce internal SystemUI decisions such as whether an individual notification has already been seen, app-specific OEM privacy features not exposed through Android ranking, or whether the OS hides overlays on a particular screen.

## Automatic icon color

In **Icon color**, turn on **Automatic icon color**, turn off **Dark background**, then choose one source. MonoStrip saves the choice. Switching stops the old reader. There is no automatic switch to a different permission or method. With the dark background on, automatic mode uses white icons without a reader.

| Source | Setup | Behavior |
| --- | --- | --- |
| Device logs (default) | Grant READ_LOGS via ADB, reopen MonoStrip and tap **Start log access**. Accept the one-time Android prompt. | Event-driven. Restart access after a process restart or when switching back. |
| Shizuku | Start Shizuku and tap **Connect Shizuku** to authorize shell access. | Event-driven. Start Shizuku again after reboot. |
| Polling | Grant DUMP via ADB and allow MonoStrip notifications. | Checks the appearance region at the strip center at the selected interval while the strip is visible. An ongoing silent notification opens MonoStrip. **Stop polling** switches to manual color. |

The current reader status and its control appear at the top of MonoStrip and under **Icon color**. Device logs and Shizuku show **Active** after receiving a valid SystemUI event. **Waiting** means there is no confirmed event yet. **Stop log access** ends the current session without revoking READ_LOGS. **Stop Shizuku listener** disconnects only MonoStrip. Stopping Shizuku or polling selects manual color. Tap **Enable automatic color** to resume.

Select **Polling** to adjust the interval from 200 to 5000 ms in 100 ms steps. The default is 800 ms. The interval is saved across restarts. Changing it updates the active timer and ongoing notification. Shorter intervals can increase battery use.

[Android 17's log access service](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android17-release/services/core/java/com/android/server/logcat/LogcatManagerService.java#423) requires a foreground app for a fresh consent request. After a denial, stop log access and retry after the one-minute decision cache expires. Both event readers filter for SystemUI UID, CommandQueueLogger and display 0 appearance changes, reading bit 8. They retain no log lines. The display-wide flag may differ from regional appearance in split screen. Polling reads the window service diagnostic stream without storing it. It follows the horizontal center of the row in either orientation and pauses when locked, asleep or without a visible row. Blocking notifications prevents polling.

## Build

Set `JAVA_HOME` and `ANDROID_HOME` to a JDK and Android SDK installation. CI uses JDK 25, Android SDK Platform 37.0 and Build Tools 36.0.0. The Gradle Wrapper downloads Gradle. The [Android app module](app/build.gradle.kts) uses built-in Kotlin support, targets JVM 17 and resolves Shizuku from Maven Central.

```sh
./test.sh
./gradlew installGithubDebug
```

Debug APKs are in `app/build/outputs/apk/github/debug/` and `app/build/outputs/apk/fdroid/debug/`. Keep an existing `debug.jks` in the repository root to update installations from the old build. New checkouts use the standard Android debug keystore.

Run `./gradlew assembleRelease` to build both unsigned APKs under `app/build/outputs/apk/<flavor>/release/`. R8 shrinks code and resources. The [R8 rules](app/r8.pro) preserve names and the Shizuku service constructor. CI passes `--project-prop ciRunNumber=RUN` for release versioning and signs both APKs in a separate job.

## Device checks

On the target phone, the first build loaded one bitmap and missed two resource icons. Adding launcher intent visibility produced three recovered icons from three saved originals. Verified the overlay below and inside the status bar. The overlay doesn't reserve space or suppress existing icons. Reboot persistence and other firmware builds are untested. Automatic color switched white → black → white in the status bar test.

## Hide the native status bar notification icons

On the tested OnePlus 15, open **Settings → Status bar → Notification icons** and select **Do not show**. Search Settings for “Status bar” if needed. Verified with the temporary ADB disable flag cleared. MonoStrip remains visible and no Shizuku integration is needed.

Choose **Show icon** to restore native icons. This setting is independent of MonoStrip and stays in effect when the overlay is off.

## Direct callback check on CPH2747_17.0.2.301

The Oplus window service has a multicast system bar appearance listener. [The registration probe](tests/Probe.java) running as ADB shell (UID 2000) returned `java.lang.SecurityException: registerSystemBarAttributesListener Requires com.oplus.permission.safe.WINDOW`. The same probe inside the app received the same exception. The phone reports that permission as signature|privileged. The standard [Android 17 status bar registration](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android17-release/services/core/java/com/android/server/statusbar/StatusBarManagerService.java#1520) replaces the current SystemUI callback. Do not use it as an observer. The current build therefore uses the filtered SystemUI log event.

## Development and releases

The GitHub repository is named monostrip. The Android app is MonoStrip, package `de.therightstuff.monostrip`.

- Run `./test.sh` to build the theme APK, run the [JUnit tests](app/src/test/kotlin/) and check Android lint. The standalone [diagnostic probe](tests/Probe.java) is not part of this build.
- Run `./tests/theme/check.sh` with one unlocked Android 15+ device or emulator connected. It installs and removes a separate test app to check light and dark modes without changing device preferences. Use `./tests/theme/check.sh --assemble-only` to build the test APK without running instrumentation.
- Run the [overlay tests](#overlay-tests) on a disposable Android 15 emulator.
- Use the Node version in `.node-version`, then run `npm ci` and `npm run validate:openspec` to check the [behavior specifications](openspec/specs/).
- Run `./docs/tla/check.sh` for [TLA+ model checking and Kotlin replay](docs/tla/README.md).

[CI](.github/workflows/ci.yaml) checks main, Renovate branches and pull requests. A successful main push triggers the [signing workflow](.github/workflows/publish.yaml). It uses the Actions secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Release versions follow 0.RUN.0 with version code 1000 + RUN.

Install a [signed release](https://github.com/agross/monostrip/releases) for a stable update path. Debug builds use different keys. Android requires uninstalling a differently signed build first, which removes its settings and grants. The release certificate SHA-256 is `78cbf017ab211b992050be2132da2f322459d7520fa0328782247cc5dd084ad3`.


Pull request runs provide a **MonoStrip-Test** artifact. Sign in to GitHub, open the CI run summary, download the artifact and extract `MonoStrip-Test.apk`. This test build uses `de.therightstuff.monostrip.diagnostic` and has no updater. Install it alongside the release in the personal profile. Disable the release strip while testing. A later CI run may use a different key, requiring removal of the previous test build only.

[Work profile testing](docs/work-profile-notifications.md) uses aggregate counts in MonoStrip Test. Posted counts callbacks (including updates) since connection. Other counts describe the latest unlocked snapshot before grouping and capacity limits. A failed original and a successful fallback can count for the same entry.

## Overlay tests

Use Python 3.9+, hardware virtualization, and the JDK and SDK described above. Install the Android SDK command-line tools under `$ANDROID_HOME/cmdline-tools/latest`. On Apple Silicon run the following commands. For Intel or AMD hosts, replace both occurrences of `arm64-v8a` with `x86_64`.

```sh
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "emulator" "platform-tools" "system-images;android-35;default;arm64-v8a"
./tests/overlay/check.py arm64-v8a
```

Each run creates a fresh Android 15 AOSP virtual device, verifies its name and pins the ADB transport. The runner removes the temporary device on exit, including failure and interruption. It never needs a PIN or an existing installation. The runner installs the F-Droid debug APK alongside MonoStrip Test to catch provider conflicts. The overlay and publisher harnesses use separate package IDs ending in `.overlay` and `.publisher`. The runner grants overlay, notification and diagnostic access only inside that emulator.

Instrumentation checks the attached windows and draws their icon views into memory to verify shape and tint. It tests posting, updates, grouping, ambient suppression, fallback, final removal, manual position, touch delivery to another app, and disabling and restoring the row. The publisher hides and restores the status bar to check visibility, notification changes during full-screen playback and polling lifetime. Both placements rotate through landscape in each direction and back without reposting. The keyguard tests cover screen off, redaction, secret omission, insufficient space, service disconnection and restoration after swipe unlock. The polling tests use the DUMP grant to check the ongoing notification and its stop action. OnePlus icon recovery on real firmware, automatic tint from vendor logs or Shizuku, and biometric unlock still need manual checks.

The last tests create a managed profile, install the synthetic publisher as profile owner, and check simultaneous personal and work icons. They remove the personal publisher and check work-only bitmap and resource icons, a simulated ColorOS original, lock filtering and profile-owner restrictions.

If boot fails, check hardware acceleration and select a free emulator port with `--port 5582`. For a missing SDK component, check `ANDROID_HOME` and the selected ABI. A failed scenario or missing instrumentation result exits nonzero. Repeat the same command for a clean run. Keep device captures, notification data and system diagnostics out of logs and bug reports.

## License

MonoStrip is free software. You can redistribute it and modify it under the terms of the [GNU General Public License](LICENSE) as published by the Free Software Foundation, either version 3 of the License or (at your option) any later version (`GPL-3.0-or-later`).

MonoStrip comes without any warranty, including the implied warranties of merchantability and fitness for a particular purpose.

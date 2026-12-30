# MonoStrip

Debug prototype for OnePlus 15 CPH2747_17.0.2.301(EX01). Runs as an Android notification listener and a non-interactive application overlay. No root, network access or changes to native notifications. Automatic color supports three selectable sources. Shizuku is optional.

Open MonoStrip and enable notification access and display over other apps if prompted. Android gives a notification listener broad access to notification contents. The code only uses icon data and package/user identity for deduplication. No notification data is logged or persisted. Launcher package visibility lets Android load icons referenced by resource ID. Only presentation preferences are saved.

- **Below status bar** shows a dark strip. **Inside status bar** places up to three icons between the existing notification icons and the centered camera on the tested display. The space depends on the clock, system icons and display scale. Adjust offsets when needed.
- MonoStrip skips its own overlay alert, suspended and ambient notifications, and icons explicitly suppressed in the status bar. It excludes low-importance notifications when Android hides silent status icons.
- **Recovered icons only** excludes notifications without a usable original Oplus icon. Otherwise the app falls back to the standard small icon. Counters refer to notifications before grouping by app. The strip tints the alpha mask, so opaque app icons can appear as solid shapes.
- **Show strip** hides the overlay without revoking access. Uninstall MonoStrip to remove its access. Portrait only. Android may hide overlays on sensitive screens. Position is manual. Native icons are still drawn by SystemUI.

## Appearance

Settings follow Android’s light or dark mode and system accent. The summary shows how many icons are on screen. Settings are grouped by status bar, lock screen, placement and icon color. The **Dark background** switch applies only to the strip. Use **Test light / dark status bar** to flip the status bar contrast, then tap it again to return to the system appearance.

## Lock screen

Version 0.12 adds an optional accessibility overlay for the awake lock screen. In MonoStrip, tap **Open accessibility settings** and choose **Downloaded apps → MonoStrip lock screen**. The service is optional. **Disable lock screen overlay** turns it off without changing other accessibility services. When disconnected, the lock screen strip stays hidden.

ColorOS hides the standard application overlay while locked. With the optional service connected, MonoStrip uses its accessibility window token to draw a separate non-touchable, non-focusable row of filtered icons. It removes that window on unlock and uses the ordinary application overlay again. The **Lock screen · from left** slider sets a separate offset, initially 101 dp to clear the carrier name at the tested screen scale. The unlocked offset and placement presets do not change it. Both modes share vertical position and size. Excess lock-screen icons are omitted to avoid the camera cutout. Adjust the lock-screen offset if the carrier label changes. The [service configuration](res/xml/lock_overlay.xml) requests no accessibility events, gesture control, screen retrieval, screenshot access or key filtering. Notification access and automatic color permissions remain separate.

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

Grant only the ADB permissions you plan to use. READ_LOGS grants broad log access and DUMP grants broad diagnostic access. Use `pm revoke` in place of `pm grant` to remove one. Switching sources leaves the grants intact.

```sh
adb shell pm grant de.therightstuff.monostrip android.permission.READ_LOGS
adb shell pm grant de.therightstuff.monostrip android.permission.DUMP
adb shell am force-stop de.therightstuff.monostrip
adb shell am start -n de.therightstuff.monostrip/.Main
```

[Android 17's log access service](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android17-release/services/core/java/com/android/server/logcat/LogcatManagerService.java#423) requires a foreground app for a fresh consent request. After a denial, stop log access and retry after the one-minute decision cache expires. Both event readers filter for SystemUI UID, CommandQueueLogger and display 0 appearance changes, reading bit 8. They retain no log lines. The display-wide flag may differ from regional appearance in split screen. Polling reads the window service diagnostic stream without storing it. It pauses when there are no eligible icons, in landscape and while locked. Blocking notifications prevents polling.

## Build

Use JDK 21, Android SDK Platform 35, Build Tools 35.0.0 and zip. Set JAVA_HOME and ANDROID_HOME, then run `./build.sh`. The script downloads Shizuku API 13.1.5 dependencies from Maven Central, makes a local debug key on first use and verifies the signed MonoStrip.apk. Keep debug.jks to update the same installation. Install with `adb install -r MonoStrip.apk`.

## Device checks

On the target phone, the first build loaded one bitmap and missed two resource icons. Adding launcher intent visibility produced three recovered icons from three saved originals. Verified the overlay below and inside the status bar. The overlay doesn't reserve space or suppress existing icons. Reboot persistence and other firmware builds are untested. Automatic color switched white → black → white in the status bar test.

## Hide the native status bar notification icons

On the tested OnePlus 15, open **Settings → Status bar → Notification icons** and select **Do not show**. Search Settings for “Status bar” if needed. Verified with the temporary ADB disable flag cleared. MonoStrip remains visible and no Shizuku integration is needed.

Choose **Show icon** to restore native icons. This setting is independent of MonoStrip and stays in effect when the overlay is off.

## Direct callback check on CPH2747_17.0.2.301

The Oplus window service has a multicast system bar appearance listener. [The registration probe](tests/Probe.java) running as ADB shell (UID 2000) returned `java.lang.SecurityException: registerSystemBarAttributesListener Requires com.oplus.permission.safe.WINDOW`. The same probe inside the app received the same exception. The phone reports that permission as signature|privileged. The standard [Android 17 status bar registration](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android17-release/services/core/java/com/android/server/statusbar/StatusBarManagerService.java#1520) replaces the current SystemUI callback. Do not use it as an observer. The current build therefore uses the filtered SystemUI log event.

## Development and releases

The GitHub repository is named monostrip. The Android app is MonoStrip, package `de.therightstuff.monostrip`.

- Run `./test.sh` to build the APK and execute the JVM tests.
- After building, run `./tests/theme/check.sh` with one unlocked Android 13+ device or emulator connected. It installs and removes a separate test app to check light and dark modes without changing device preferences.
- Use the Node version in `.node-version`, then run `npm ci` and `npm run validate:openspec` to check the [behavior specifications](openspec/specs/).
- Run `./docs/tla/check.sh` for [TLA+ model checking and Java replay](docs/tla/README.md).

[CI](.github/workflows/ci.yaml) checks main, Renovate branches and pull requests. A successful main push triggers the [signing workflow](.github/workflows/publish.yaml). It uses the Actions secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Release versions follow 0.RUN.0 with version code 1000 + RUN.

Install a [signed release](https://github.com/agross/monostrip/releases) for a stable update path. Debug builds use different keys. Android requires uninstalling a differently signed build first, which removes its settings and grants. The release certificate SHA-256 is `78cbf017ab211b992050be2132da2f322459d7520fa0328782247cc5dd084ad3`.

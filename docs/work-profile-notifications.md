# Work profile notifications

Install MonoStrip in the personal profile. Unlock both profiles, enable **Show strip**, turn off **Recovered icons only** and leave room for both icons. Keep native icons visible until you confirm that an alerting work notification appears. MonoStrip groups icons by package and profile and hides work icons on the lock screen.

The [Find X10 reporter](https://github.com/agross/monostrip/issues/13#issuecomment-8292788122) saw personal and work icons together on ColorOS 17 with MonoStrip Test, without Shizuku or DUMP. Two work entries used recovered icons and one used its standard icon. The counts do not distinguish a direct load from a retry. The test package also has its own notification grant and may have different policy. The original cause remains unknown.

## Delivery and policy

Keep MonoStrip in the personal profile. Android [ignores listeners running inside a work profile](https://developer.android.com/reference/android/service/notification/NotificationListenerService). The work profile owner can [restrict personal listeners by package](https://developer.android.com/reference/android/app/admin/DevicePolicyManager#setPermittedCrossProfileNotificationListeners(android.content.ComponentName,%20java.util.List)). By default this policy permits all listeners. An empty list permits only system listeners, so a notification visible in the system shade can still be unavailable to MonoStrip.

AOSP checks listener visibility in [NotificationManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/notification/NotificationManagerService.java#10993). [ManagedServices.enabledAndUserMatches](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/notification/ManagedServices.java#1946) checks current profile membership and device policy for cross-profile delivery. These checks describe AOSP. The report alone cannot establish Island’s policy or ColorOS behavior.

[Island’s profile-owner provisioning code](https://github.com/oasisfeng/island/blob/a119021d3bb86a601a95d8229940274fe856922f/engine/src/main/java/com/oasisfeng/island/provisioning/IslandProvisioning.java#L334-L338) explicitly passes `null` to remove this restriction. Verify the installed version and effective policy before attributing the issue to Island. Android also checks [listener type and package filters](https://github.com/aosp-mirror/platform_frameworks_base/blob/android16-release/services/core/java/com/android/server/notification/NotificationManagerService.java#L11969-L11984) when building the [active list](https://github.com/aosp-mirror/platform_frameworks_base/blob/android16-release/services/core/java/com/android/server/notification/NotificationManagerService.java#L5990-L6036).

## Missing icons

The [listener](../app/src/main/kotlin/de/therightstuff/monostrip/Strip.kt) checks delivery and eligibility before loading icons. A resource retry cannot increase the eligible count.

1. If the work entry is absent from `activeNotifications`, check personal notification access and the profile owner’s allowlist.
2. If present but excluded before `eligible++`, check ranking, silent-icon settings and lock visibility.
3. If eligible, check whether `oplus_small_icon` loads. MonoStrip groups by user and package and tries `smallIcon` only when recovered-only mode is off. [Icon.loadDrawable](https://developer.android.com/reference/android/graphics/drawable/Icon#loadDrawable(android.content.Context)) receives the personal service context. For uncached resource icons, [AOSP Icon](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/graphics/java/android/graphics/drawable/Icon.java#446) uses that context’s package manager. A work-only package may fail to resolve even when delivery succeeds.

## Android 15 emulator results

The personal listener received both profiles' notifications. The original loader already displayed work-only bitmaps, standard resources and a simulated ColorOS resource original. For a work resource without a package name, MonoStrip looks up the posting app directly. For a named work resource, it retries a failed normal load through [LauncherApps.getApplicationInfo](https://developer.android.com/reference/android/content/pm/LauncherApps#getApplicationInfo(java.lang.String,%20int,%20android.os.UserHandle)) and [PackageManager.getResourcesForApplication](https://developer.android.com/reference/android/content/pm/PackageManager#getResourcesForApplication(android.content.pm.ApplicationInfo)). Android 15 allowed both lookups. The profile owner could block delivery while the work app still saw its active notification.

## ColorOS test

Install MonoStrip Test in the personal profile. Disable the release strip, grant notification and overlay access to the test app, and keep native icons visible. Unlock both profiles, enable Show strip, leave room for both icons and disable Recovered icons only. Compare Other profiles before and after a synthetic alerting work notification. Leave the alert active.

- If neither posted nor active increases, check listener access, package filters and administrator policy. An allowlist must include the test package separately.
- If posted increases but active stays unchanged, a callback reached MonoStrip. The active snapshot may have omitted the entry or the app may have updated an existing one.
- If active increases but eligible does not, check silent, ambient and suppressed status icons.
- If eligible increases, compare recovered, fallback and failed loads. A successful load can still share a slot or exceed row capacity.

Share only aggregate changes and whether an icon appeared. Do not send screenshots, app names, notification contents or logs.

## Shizuku and DUMP

Keep the existing [tint sources](https://github.com/agross/monostrip/blob/b8f192f2ae52c38c0870146961fc775b88ee7525/openspec/specs/automatic-tint/spec.md#L9-L27) independent of notification access. [DUMP](https://developer.android.com/reference/android/Manifest.permission#DUMP) grants diagnostic access. Android’s [privileged active-notification query](https://github.com/aosp-mirror/platform_frameworks_base/blob/android16-release/services/core/java/com/android/server/notification/NotificationManagerService.java#L5349-L5383) checks a separate permission and app operation. A Shizuku shell bridge would require independent privilege and OEM testing. Avoid polling dumps or using shell access to circumvent profile policy. Neither provides a supported extension of the listener’s visibility.

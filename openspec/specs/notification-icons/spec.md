# Notification icons

## Purpose
Recover monochrome notification glyphs on ColorOS while leaving Android notifications intact.

## Requirements

### Requirement: Minimum Android version
MonoStrip SHALL require Android 15 (API 35) or later.

#### Scenario: Installation on an older device
- **WHEN** a user tries to install MonoStrip on Android 14 or earlier
- **THEN** Android rejects the APK because its minimum SDK exceeds the device API level

### Requirement: Respect notification eligibility
MonoStrip SHALL ignore its own notifications and Android's overlay alert for MonoStrip. For ranked entries it SHALL exclude suspended, ambient and status-bar-suppressed items and honor the system silent-icon preference.

#### Scenario: A silent weather notification has no native icon
- **WHEN** Android hides silent status icons and an entry has importance below default
- **THEN** the strip omits the entry even if an original icon is available

#### Scenario: Polling starts
- **WHEN** MonoStrip posts its polling notice
- **THEN** neither the notice nor the system alert for this overlay adds an icon

### Requirement: Recover and group drawable icons
For unrestricted entries MonoStrip SHALL prefer a loadable oplus_small_icon, skip URI icons and use the standard small icon only when recovered-only mode is off. It SHALL show at most one icon per user and package and honor the configured maximum.

#### Scenario: An original cannot be loaded
- **WHEN** the first notification has no usable original and recovered-only mode is enabled
- **THEN** a later notification from that package with a usable original can still supply its icon

#### Scenario: Normal fallback
- **WHEN** fallback is enabled and only the standard small icon loads
- **THEN** MonoStrip applies the same rendering rules as for a recovered icon

### Requirement: Render monochrome glyphs
MonoStrip SHALL extract a contrasting foreground from static, mostly opaque tiles with a uniform outer background regardless of the posting package. It SHALL apply the current tint to the resulting mask. Extraction SHALL operate only on icons selected for display after privacy filtering.

#### Scenario: A light or dark glyph on a solid tile
- **WHEN** a selected icon contains a distinct foreground on a flat tile, such as a white download arrow on green
- **THEN** the strip shows the tinted foreground with the tile background removed and preserves the glyph proportions

#### Scenario: No reliable foreground
- **WHEN** an icon is animated, cannot be sampled, has sparse coverage, or lacks a distinct foreground or uniform background
- **THEN** the strip tints the original alpha mask

### Requirement: Keep the overlay local and passive
MonoStrip SHALL show at most one non-interactive row in portrait and either landscape direction for both Inside status bar and Below status bar. It SHALL require notification and overlay access and disappear when disabled, empty or the display is non-interactive. It SHALL leave native icon settings to the user and SHALL NOT log, persist or transmit notification data.

#### Scenario: Start or rotate in landscape
- **WHEN** the listener connects or the display rotates with a visible status bar, eligible icons, room and access
- **THEN** the row appears without opening settings or waiting for a notification change
- **AND** returning to portrait restores placement without changing saved preferences or requesting grants

#### Scenario: Set vertical placement independently
- **WHEN** the user adjusts either top offset
- **THEN** MonoStrip SHALL retain independent portrait and landscape offsets, sharing the landscape value across both directions and using the same pair while locked
- **AND** the Inside status bar preset SHALL set 13 dp in portrait and 9 dp in landscape
- **AND** the Below status bar preset SHALL set 44 dp in both orientations

#### Scenario: Upgrade from a shared top offset
- **WHEN** no landscape value has been saved
- **THEN** MonoStrip SHALL keep the previous portrait value and initialize landscape to 9 dp for 13 dp, otherwise to the previous value

#### Scenario: Strip unavailable
- **WHEN** access is missing, the strip is disabled, the display is asleep or no eligible icons remain
- **THEN** the row stays hidden across rotations

#### Scenario: Native icons are disabled in ColorOS
- **WHEN** the user chooses Do not show and an eligible notification remains
- **THEN** the overlay can still render it without modifying or reposting the notification

### Requirement: Follow status bar visibility
While unlocked, both placements SHALL display icons only while Android reports the status bar visible, in every orientation. The separate lock screen overlay SHALL follow keyguard privacy rules independently of the foreground app. MonoStrip SHALL react to status bar visibility changes without polling or requiring extra permissions. Hiding individual status items SHALL NOT hide the strip.

#### Scenario: An app hides the status bar
- **WHEN** an app hides the status bar while the strip is visible
- **THEN** the icons and their background disappear without waiting for a notification change
- **AND** the strip stays hidden across notification updates, rotation and window recreation while the bar remains hidden

#### Scenario: First notification during full-screen playback
- **WHEN** an eligible notification arrives while the status bar is hidden
- **THEN** no row flashes on screen

#### Scenario: The status bar returns
- **WHEN** Android reports the status bar visible again
- **THEN** MonoStrip restores the currently eligible icons at the current placement without a repost
- **AND** all access, lock privacy and space restrictions still apply

### Requirement: Position the strip from SystemUI bounds
For automatic inside-bar placement with DUMP and PACKAGE_USAGE_STATS, MonoStrip SHALL add the configured 0–24 dp gap (default 0 dp) to the rightmost visible clock or operator edge in the SystemUI start container. It SHALL cache only numeric geometry in memory and refresh on events or explicit requests without layout polling. The padded row SHALL fit the display and avoid side navigation bars and cutouts intersecting its height in both modes.

#### Scenario: Flip between landscape directions
- **WHEN** rotation changes even without a dimension change
- **THEN** discard both cached edges, ignore previous measurements and recompute safe bounds

#### Scenario: Limited space on either side
- **WHEN** the requested row would cross a safe boundary or measured end limit
- **THEN** render as many whole icons as fit, including exact fits, without backing over a measured label
- **AND** hide the row until space returns if no whole icon fits

#### Scenario: Keyguard replaces the clock with a longer carrier
- **WHEN** the display locks and the carrier ends farther right than the normal clock
- **THEN** the locked strip uses the carrier edge and preserves the unlocked offset for unlock

#### Scenario: Hidden clock
- **WHEN** the clock is explicitly hidden and no operator label occupies the row
- **THEN** the strip begins at the start content inset plus the configured gap

#### Scenario: Manual fallback
- **WHEN** the strip is below the status bar, automatic positioning is off, a grant is missing or measurement fails
- **THEN** use the saved manual dp offsets for the current lock state, adjusting only the rendered position for safe bounds

#### Scenario: Repeated notification updates
- **WHEN** notifications arrive while the layout stays unchanged
- **THEN** the strip reuses cached geometry without another diagnostic request

#### Scenario: The clock changes width
- **WHEN** Android broadcasts a minute change while automatic placement is active and unlocked
- **THEN** MonoStrip remeasures the status bar without reading the notification shade or discarding the cached carrier bounds
- **AND** minute changes while locked or asleep do not request a measurement

#### Scenario: Transparent strip begins immediately after the time
- **WHEN** automatic placement is active, the background is off and the gap is zero
- **THEN** the first icon box starts at the measured label edge with no outer padding
- **AND** 4 dp of spacing separates adjacent icon boxes without trailing space

### Requirement: Respect profile boundaries
MonoStrip SHALL use only entries visible to its personal notification listener. While unlocked it SHALL resolve other-profile resource icons for the posting user, preserve bitmap and fallback handling, and keep each profile's slot independent. It SHALL omit other profiles while locked.

#### Scenario: Same package in two profiles
- **WHEN** Android delivers eligible personal and work notifications from one package with room for both
- **THEN** each profile supplies its own icon

#### Scenario: Work resource lookup
- **WHEN** a work resource icon has no package name
- **THEN** MonoStrip resolves its ID in the posting application for the posting user

#### Scenario: Named work resource fails to load
- **WHEN** normal loading of a named work resource returns no drawable or throws a runtime exception
- **THEN** MonoStrip retries the named package and resource ID for the posting user

#### Scenario: Work-only application
- **WHEN** a work-only application's original resource cannot be accessed
- **THEN** MonoStrip can still use its accessible standard icon if fallback is enabled

#### Scenario: Unavailable work original in recovered-only mode
- **WHEN** a work original cannot be loaded and recovered-only mode is enabled
- **THEN** the standard icon does not occupy a slot

#### Scenario: Profile restricted
- **WHEN** policy withholds a notification or the active snapshot loses it
- **THEN** the next refresh omits it without privileged retrieval

### Requirement: Isolated diagnostic build
Pull requests SHALL provide a separately installable MonoStrip Test APK with distinct provider authority, test signing and no updater. Release APKs SHALL exclude profile counters and their labels. Only test builds SHALL show in-memory aggregate profile counts for delivery, eligibility and icon resolution.

#### Scenario: Troubleshoot a missing work icon
- **WHEN** the unlocked test strip refreshes
- **THEN** settings distinguish posted callbacks since connection, active entries, eligible entries, recovered icons, fallback icons and failed loads by profile without identifying apps or notifications

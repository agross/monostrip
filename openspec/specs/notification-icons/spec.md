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
The strip SHALL be non-interactive, require notification and overlay access, and disappear when disabled, empty, non-interactive or in landscape. It SHALL leave native icon settings to the user and SHALL NOT log, persist or transmit notification data.

#### Scenario: Native icons are disabled in ColorOS
- **WHEN** the user chooses Do not show and an eligible notification remains
- **THEN** the overlay can still render it without modifying or reposting the notification

### Requirement: Position the strip from SystemUI bounds
For automatic inside-bar placement with DUMP and PACKAGE_USAGE_STATS, MonoStrip SHALL use the rightmost visible clock or operator edge in the appropriate SystemUI start container, add the configured 0–24 dp gap (default 0 dp), and fit only whole icons before the camera. It SHALL retain only numeric layout data in memory and refresh on layout-related events or explicit requests without an app polling timer.

#### Scenario: Keyguard replaces the clock with a longer carrier
- **WHEN** the display locks and the carrier ends farther right than the normal clock
- **THEN** the locked strip uses the carrier edge and preserves the unlocked offset for unlock

#### Scenario: Hidden clock
- **WHEN** the clock is explicitly hidden and no operator label occupies the row
- **THEN** the strip begins at the start content inset plus the configured gap

#### Scenario: Manual fallback
- **WHEN** the strip is below the status bar, automatic positioning is off, a grant is missing or measurement fails
- **THEN** the corresponding manual offset remains usable without changing the saved values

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

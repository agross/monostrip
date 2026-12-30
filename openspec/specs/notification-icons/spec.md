# Notification icons

## Purpose
Recover monochrome notification glyphs on ColorOS while leaving Android notifications intact.

## Requirements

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
- **THEN** MonoStrip renders its tinted alpha mask

### Requirement: Keep the overlay local and passive
The strip SHALL be non-interactive, require notification and overlay access, and disappear when disabled, empty, non-interactive or in landscape. It SHALL leave native icon settings to the user and SHALL NOT log, persist or transmit notification data.

#### Scenario: Native icons are disabled in ColorOS
- **WHEN** the user chooses Do not show and an eligible notification remains
- **THEN** the overlay can still render it without modifying or reposting the notification

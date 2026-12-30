# Settings appearance

## Purpose
Keep MonoStrip settings legible in the Android system theme while preserving independent notification icon controls.

## Requirements

### Requirement: Follow the system palette and mode
MonoStrip SHALL use Android dynamic colors and follow the current light or dark mode for the launch background, settings surfaces, controls, status bar and navigation bar. Android 13 SHALL use the system tonal palette. Android 14 and later SHALL use the corresponding Material system color roles.

#### Scenario: Android switches to dark mode
- **WHEN** Android changes from light to dark while settings are open
- **THEN** the app shows dark surfaces with light foregrounds and light system bar icons
- **AND** the current scroll position and saved overlay settings are preserved

#### Scenario: System accent changes
- **WHEN** the user changes the system palette and opens settings
- **THEN** the summary uses the primary container and its paired foreground
- **AND** primary actions use the current accent and its paired foreground

### Requirement: Separate appearance from overlay behavior
The settings screen SHALL show the displayed icon count and group controls by status bar, lock screen, placement and icon color. Changing the UI theme SHALL NOT change the saved tint source, manual color or strip background.

#### Scenario: Test status bar contrast
- **WHEN** the user taps the status bar test button
- **THEN** only the status bar switches to the opposite appearance
- **AND** tapping again restores the theme appearance without editing preferences

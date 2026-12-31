# Automatic tint

## Purpose
Follow status bar contrast with a user-selected reader and explicit permission boundaries.

## Requirements

### Requirement: Select one reader
MonoStrip SHALL allow device logs, Shizuku events or DUMP polling, stop the previous reader on source change, and never escalate to another source on failure. Manual mode SHALL use the chosen tint. Automatic mode with a dark background SHALL use white without a reader.

#### Scenario: Shizuku is unavailable
- **WHEN** the selected Shizuku server stops
- **THEN** MonoStrip reports the reader state without starting polling or requesting log access

### Requirement: Report event reader status and allow stopping
Log and Shizuku readers SHALL filter SystemUI display-zero appearance events, use bit 8 for black icons when set and white when clear, and retain no log lines. MonoStrip SHALL distinguish waiting from confirmed activity and provide a stop control.

#### Scenario: Log consent expires
- **WHEN** a new log session requires Android consent
- **THEN** the user can start it from the foreground and the reader reports active only after a valid event

#### Scenario: Stop a session
- **WHEN** the user stops log access
- **THEN** the reader stops without revoking the underlying permission

### Requirement: Bound and disclose polling
Polling SHALL require DUMP and enabled notifications, use the region at the strip center, and run only for a visible unlocked row. The saved interval SHALL default to 800 ms and be adjustable from 200 to 5000 ms in 100 ms steps. An ongoing silent notice SHALL show the interval and a stop action.

Rotation SHALL preserve the selected mode and source. Landscape alone SHALL NOT pause polling.

#### Scenario: Tint after rotation
- **WHEN** a visible unlocked row moves while polling is eligible
- **THEN** sample at the new horizontal center and ignore results for the old position
- **AND** pause polling when locked, asleep or without eligible icons

#### Scenario: Full-screen playback interrupts polling
- **WHEN** Android hides the status bar during polling
- **THEN** the timer and notice disappear
- **AND** polling resumes when the bar returns if the row is still eligible and polling remains selected

#### Scenario: Rotate with other tint modes
- **WHEN** a manual color or event reader is selected
- **THEN** retain that color or reader without starting polling

#### Scenario: Change interval during polling
- **WHEN** the user selects 1200 ms
- **THEN** both timer and notice update to 1200 ms

#### Scenario: Stop from notification
- **WHEN** the user taps Stop polling
- **THEN** the timer and notice disappear and manual color is selected

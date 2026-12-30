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

#### Scenario: Change interval during polling
- **WHEN** the user selects 1200 ms
- **THEN** both timer and notice update to 1200 ms

#### Scenario: Stop from notification
- **WHEN** the user taps Stop polling
- **THEN** the timer and notice disappear and manual color is selected

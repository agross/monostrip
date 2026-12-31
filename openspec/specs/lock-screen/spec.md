# Lock screen

## Purpose
Show only permitted icons while the keyguard is visible and restore the normal row on unlock.

## Requirements

### Requirement: Isolate locked and unlocked windows
MonoStrip SHALL use only the optional accessibility overlay while locked and only the application overlay while unlocked. It SHALL request no screen reading, gestures or accessibility events and SHALL display neither row on screen off or always-on display.

The strip SHALL follow the keyguard's actual orientation and enforce privacy before loading icons on every transition.

#### Scenario: Lock while rotating
- **WHEN** the keyguard appears during rotation
- **THEN** remove the application row and display only privacy-filtered icons through the connected accessibility overlay
- **AND** show neither row without that overlay, with lock notifications disabled, asleep or on always-on display

#### Scenario: Refresh before the first lock frame
- **WHEN** another refresh arrives after the filtered row is registered but before Android attaches it
- **THEN** update the same window and display one privacy-filtered row without another notification

#### Scenario: Unlock in landscape
- **WHEN** the keyguard clears in landscape
- **THEN** remove the locked row and restore the eligible application overlay at current unlocked bounds when the status bar is visible, without a notification change

#### Scenario: Accessibility disconnects
- **WHEN** the lock overlay service disconnects while locked
- **THEN** the locked row disappears without falling back to the application overlay

#### Scenario: User-present broadcast is missing
- **WHEN** the keyguard clears during the wake check
- **THEN** MonoStrip refreshes the normal row without waiting for another notification

### Requirement: Enforce lock screen privacy before loading icons
MonoStrip SHALL honor device policy and lock-screen notification, private and silent settings. It SHALL omit other profiles, missing rankings or channels, and any secret visibility. For redaction it SHALL load only the public small icon or a lock glyph.

#### Scenario: A private notification contains a dynamic icon
- **WHEN** private content is disabled and there is no public icon
- **THEN** the row uses a lock glyph without loading the private icon

#### Scenario: Policy changes
- **WHEN** the lock screen notification setting becomes disabled
- **THEN** even previously visible public icons disappear

### Requirement: Reserve space for the carrier and camera
MonoStrip SHALL use an independent manual lock-screen fallback initially set to 101 dp and limit the row to whole icons before the camera boundary.

#### Scenario: A long carrier label requires extra room
- **WHEN** manual placement is in use and the user increases the lock offset until no whole icon fits
- **THEN** the locked row disappears and the unlocked offset stays unchanged

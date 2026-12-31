# App updates

## Purpose
Keep GitHub installations current without relying on notification listener access. F-Droid manages updates for its own build.

## Requirements

### Requirement: Distribution-specific updates
The F-Droid APK SHALL omit the GitHub updater, its settings and its network, boot and package installation permissions. Both release flavors SHALL share a package name, version and signing certificate.

#### Scenario: Install the F-Droid release
- **WHEN** a user opens F-Droid build settings
- **THEN** no update controls appear and no update check runs
- **AND** the APK contains no updater job, update provider, network client or installer permission

#### Scenario: GitHub publishes both APKs
- **WHEN** a GitHub installation checks a release with both APKs
- **THEN** it selects only the original GitHub APK and its matching checksum

### Requirement: Independent checks
The GitHub build SHALL persist one network-constrained daily check from first settings launch, join manual and scheduled requests, and honor GitHub retry deadlines across restarts. Only public release requests over HTTPS SHALL leave the updater, without notification data, app lists, preferences, diagnostics or personal identifiers.

#### Scenario: Android defers a job
- **WHEN** the device reboots or loses connectivity
- **THEN** Android retains one periodic schedule and checks when permitted without replaying missed checks
- **AND** notifications, lock privacy and overlay rendering work offline without starting checks

#### Scenario: Manual refresh during a scheduled check
- **WHEN** the user taps Check for updates
- **THEN** settings shows progress and the shared result without resetting the schedule

#### Scenario: Check fails
- **WHEN** GitHub limits requests, a bounded request fails or the response is unusable
- **THEN** automatic failure is quiet and a manual failure shows inline retry guidance, including any deadline
- **AND** a cached newer offer remains visible as last known, never as an up-to-date result

### Requirement: Stable releases only
The updater SHALL compare numeric components with trailing zero padding and only offer newer stable agross/monostrip releases with the matching project APK URL.

#### Scenario: Numeric increase
- **WHEN** 0.100.0 with monostrip-0.100.0.apk follows 0.99
- **THEN** settings shows the version, available notes, Download and install and a separate direct APK link without downloading or requesting access

#### Scenario: Already current
- **WHEN** the installed version is 0.100 and the latest is 0.100.0 or older
- **THEN** a successful manual check reports no update and removes the old offer

### Requirement: Update notifications
The GitHub build SHALL request notification permission once for updates when settings first opens if needed. After a successful manual or scheduled check it SHALL notify once per continuous offer on a dedicated App updates channel when Android permits delivery.

#### Scenario: Review an available update
- **WHEN** a check finds a newer stable release and notifications are allowed
- **THEN** a dismissible notification names the version and replaces any earlier update notification
- **AND** tapping it opens the App updates section without starting a download or installation

#### Scenario: Avoid repeat alerts
- **WHEN** the same version remains available across checks or process restarts
- **THEN** the app does not post it again even after dismissal
- **AND** failed or rate-limited checks never post a cached offer

#### Scenario: Notifications disabled
- **WHEN** Android blocks app notifications or the App updates channel
- **THEN** the offer remains available in settings without being marked as notified
- **AND** a later failed check prevents announcing the cached offer until another successful check

#### Scenario: Permission granted after the check completes
- **GIVEN** the latest check succeeded with an unannounced newer release while notifications were disabled
- **WHEN** settings resumes with notification permission and the App updates channel enabled
- **THEN** the app SHALL immediately announce the offer once without a new request or a change to the retry deadline

#### Scenario: Remove an obsolete alert
- **WHEN** a successful check finds no update or the app detects the offered version is installed
- **THEN** the app cancels the update notification and clears its notification record

### Requirement: User-controlled installation
The GitHub build SHALL download only on request, verify before installation, and require Android confirmation for every upgrade.

#### Scenario: Download interrupted
- **WHEN** the user cancels during progress or a transfer fails
- **THEN** partial files are discarded and no automatic retry or installer starts

#### Scenario: Verification fails
- **WHEN** the published .apk.sha256, package, signer, selected version or higher version code cannot be verified
- **THEN** the app discards the file and offers a fresh check instead of an installation or browser bypass

#### Scenario: Permission or confirmation refused
- **WHEN** the user declines installation access, cancels the Android prompt or installation fails
- **THEN** settings explains the outcome and waits for explicit user action

#### Scenario: Upgrade confirmed
- **WHEN** the user grants access for a requested update and approves the verified upgrade in Android
- **THEN** the new version retains settings and removes its offer on launch

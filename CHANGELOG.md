# Changelog

All notable changes to this independent fork are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow Semantic Versioning where practical.

## [Unreleased]

- After a campaign choice, startup notices name the original PC or Android campaign and tell you which device still needs to open the game. Once both have confirmed the choice, MinSync shows a completion notice.

- The guide now explains where to save the campaign and where to continue, with a Finish action. Sync options include hover and touch help. Campaign comparison uses a scrollable two-column table, and Save and Quit distinguishes a campaign ready to sync from one the other device has received.

- The Windows folder picker accepts pasted paths. Both devices show the selected folder in a confirmation panel. Setup instructions keep wrapped lines aligned with their step, and settings give pending campaign decisions priority.
- Both devices now show the same six setup steps. Numbered instructions cover the Syncthing fields, folder suggestions, pairing and first save. The guide remembers its position and links to the full instructions in the repository.
- Delivery setup explains where to copy the API key, preserves entries after an error and shows the certificate field for HTTPS. The map checks incoming saves, while the delivery button checks receipt on the other device. Backup exports and campaign decisions describe their effects.

### 0.3.0-beta.5

- On first setup, browsing to the mod JAR no longer makes an empty campaign appear in the comparison.
- Choosing a backup folder that overlaps the shared folder or is synced by Syncthing now explains where to put local backups.
- Saving and quitting a campaign sector confirms the local save after checking the newly written sector file. A failed write keeps Mindustry's error visible.
- Save & Quit reports whether the sector was published and lets you retry a failed publication. The pending-delivery notice can be disabled in Sync options.
- With delivery verification configured on both devices, the sender can see when the receiver has opened Mindustry and verified that exact save. A brief notification is optional.
- Entering the campaign or resuming Android checks for pending progress. Players can save an active sector before returning to the menu. Compatible imports still take effect on a cold start.
- Campaign comparison names the PC and Android copies. Restoring an exported alternative keeps both backups available.
- If the backup folder prevents a campaign choice from being saved, MinSync identifies the backup problem and leaves both campaigns available for another attempt.
- In the menu, comparison opens automatically when both campaigns have changed. Sync options let you show a notice first or start the comparison with all differing saves and unlocks expanded.

### 0.3.0-beta.4

- Two devices can start offline in the same new shared folder and later compare their campaigns. Each writes a separate folder marker. Existing shared markers are still recognized.
- A payload that arrives before its manifest now shows an incomplete-transfer status. Recheck after Syncthing finishes and restart to import.
- ZIPs exported from Campaign backups preserve campaign progress and leave MinSync unlinked on restore. Protocol backups retain their original bytes.
- Shared folders containing an unrelated Android directory can be linked. Backup selection rejects detectable Syncthing roots.
- Closing a fresh installation before playing no longer publishes an empty campaign. If an interrupted import still needs recovery, the status tells the player to recover it.
- The comparison names unlocks exclusive to each campaign and can show every differing save. Autosave keeps the comparison available. Rechecking a pending choice verifies its local backups. An unapplied choice with a missing or damaged backup can be compared again.
- First pairing also protects devices with research, schematics or maps and no saved sectors. Their owner can choose what to keep before any import.
- Campaign backups can be exported while unlinked or when the device's sync history is unreadable.
- If storage fills up during a pre-import backup, the game keeps the current campaign and removes the unfinished ZIP. After a forced close, the next import reclaims space from this device's interrupted backup and preserves verified backups and other devices' copies.

- Verified a campaign round trip with the local beta.4 on official Mindustry 160.5 between Windows and a Galaxy A55 running Android 16. Both devices backed up their previous campaign. The phone reopened Erekir and the mod-added planet after two restarts.

### 0.3.0-beta.3

- Link an existing Syncthing folder once on each device. MinSync creates its transfer directory and keeps local backups automatically. Existing installations keep their paths and sync preferences.
- Settings now show the next action first. Export a recovery ZIP from Campaign backups or change individual sync switches in Sync options.
- Added a catalog subtitle, repository link, icon and bilingual Workshop listing with a preview.

### 0.3.0-beta.2

- Either device can start the first handoff or choose between divergent campaigns. The comparison lists differing saves, shows the source and asks for confirmation.
- A confirmed choice can be played offline after a full restart. Protocol 2 records the two branches, the choice and its acknowledgement. Incompatible offline decisions stay pending for another review.
- Both branches are verified and retained in the local backup folder. Local play after a choice survives delivery of the matching acknowledgement.
- An installed campaign on first pairing requires a choice. Incomplete latest packages wait for delivery. Hot reload defers transaction recovery until a full restart.

### Validation pending for the published beta.2

- Complete the controlled Android → PC → Android real-device round trip.
- Confirm imported active and inactive sectors survive the next autosave and a second restart.
- Confirm pre-import backups and localized success, conflict, error, and retry states on both platforms.

## [0.3.0-beta.1] - Unreleased

### Added

- Sequential generation and lineage protocol with separate PC and Android outboxes and alternating slots.
- Payload-before-manifest publication, declared size, SHA-256, producer identity, generation UUID, base generation, and sequence validation.
- Mandatory verified pre-import backups, bounded retention, transactional staging, journal recovery, and rollback.
- ZIP path, scope, collision, checksum, size, and compatibility validation.
- Syncthing conflict detection and durable local-change state.
- Safe cold-start import gate and a settings status/recheck action for packages that cannot yet be imported.
- Android Storage Access Framework folder selection with persisted permission support.
- One-way validation of a final pending 0.2.0 package so both devices can migrate together to 0.3.0-beta.1 without discarding an in-flight generation.
- English, Spanish, and retained French interface resources.
- Automated protocol, archive, state, lineage, recovery, and ping-pong tests.
- Reproducible universal JAR packaging and artifact audit for Windows and Android.
- English and Spanish setup, recovery, QA, release, and Workshop documentation.

### Changed

- Replaced timestamp winner selection with explicit lineage; system clock differences no longer select progress.
- Generalized preserved campaign settings so planets added by future game versions or content mods are not limited to named vanilla planets.
- Export-disable behavior is respected by every export trigger.

### Security

- Rejects incomplete, self-produced, divergent, oversized, altered, out-of-scope, traversal, case-colliding, or incompatible packages.
- Avoids logging full user-selected paths and preserves a failed package for diagnosis.

## [0.1] - Original project

- Initial release by [ascpial](https://github.com/ascpial/MindustryAutoSync), licensed under GPL-3.0.

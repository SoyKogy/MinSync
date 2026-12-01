# Changelog

All notable changes to this independent fork are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow Semantic Versioning where practical.

## [Unreleased]

### 0.3.0-beta.2

- Either device can start the first handoff or choose between divergent campaigns. The comparison lists differing saves, shows the source and asks for confirmation.
- A confirmed choice can be played offline after a full restart. Protocol 2 records the two branches, the choice and its acknowledgement. Incompatible offline decisions stay pending for another review.
- Both branches are verified and retained in the local backup folder. Local play after a choice survives delivery of the matching acknowledgement.
- An installed campaign on first pairing requires a choice. Incomplete latest packages wait for delivery. Hot reload defers transaction recovery until a full restart.

### Validation pending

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

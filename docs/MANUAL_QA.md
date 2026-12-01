# Manual QA checklist

This checklist is intentionally precise because automated tests cannot prove Mindustry's live in-memory sector behavior, Android lifecycle behavior, Syncthing delivery, or platform UI. Use disposable test progress or verified independent exports. Record the JAR SHA-256, Mindustry version, OS/Android version, and result for every run.

## Preconditions

- Install the exact same candidate JAR and Mindustry build on both devices.
- Create one fresh shared Syncthing folder and a different local backup folder on each device.
- Confirm backup folders are not synchronized, nested, storage roots, or inside Mindustry data.
- Pair Syncthing, wait for **Up to Date / Al día**, and keep only the sender's game open.
- Keep an independent Mindustry export outside all test folders.
- Use a recognizable disposable sector change, such as a placed block and a resource-count change.

## Automated gates

Run `./gradlew clean verifyUniversalJar --no-daemon` before the manual tests. The suite covers archive scope and traversal, case-insensitive collisions, manifests, size/SHA-256, bounded input, corrupted state fallback, lineage, divergent edits, rollback/recovery, Syncthing conflict detection, export-disable behavior, and the protocol ping-pong model. The JAR audit covers DEX 035, required metadata, duplicates, and accidental dependency embedding.

Automated coverage does not convert any unchecked real-device item below into a pass.

### Verified on Windows, 2026-11-30

- The 159.7 standalone client imported a verified Android publication on a private clone. The active sector loaded the incoming metadata, underwent a normal in-game autosave and retained a test change across two further process starts. An inactive sector remained byte-identical.
- The English and Spanish desktop dialogs showed the two named campaigns and their sector metadata. Both cancellation points returned without staging a decision. The Spanish comparison also ran at 500 pixels wide.
- Two isolated coordinator profiles exercised both platform roles with real campaign snapshots. The Android role chose the PC snapshot while disconnected, continued playing, reconciled the response and handed the additional progress back. This used filesystem storage on Windows.
- The automated suite ran against 159.7, 160.4 and 160.8. The latter builds have compile/test coverage. A package from a different game build was blocked.
- Physical Android SAF access, permission revocation, force-stop/resume, an actual Syncthing round trip and a live sector on a content-mod planet still need device evidence.

## A. Packaging, configuration, and localization

- [ ] **1. Clean build:** build from a clean checkout using only documented JDK/SDK inputs; confirm one versioned universal JAR is produced.
- [ ] **2. Windows install:** import that JAR through the Windows mod manager, restart, and confirm the mod loads without dependency or duplicate-mod errors.
- [ ] **3. Android install:** import the same JAR through Android's mod manager, fully restart, and confirm it loads.
- [ ] **4. English UI:** inspect every Auto Sync setting, status, error, conflict, permission, incompatibility, backup, retry, and confirmation string in English.
- [ ] **5. Spanish UI:** switch the game language and inspect the same surfaces in Spanish; no visible key or unintended English fallback may remain.
- [ ] **6. Folder validation:** verify storage/drive roots, overlapping selections, Mindustry-internal data, a synchronized backup folder, and an unwritable folder are rejected with actionable text.
- [ ] **7. Android permission persistence:** grant both SAF folders, fully force-stop/reopen twice, and confirm the selections remain usable.
- [ ] **8. Revoked SAF permission:** revoke one folder permission outside the game, reopen, and confirm the package remains pending with a permission-specific reselect/retry message.
- [ ] **9. Shared-root identity change:** point one device at a different empty shared folder and confirm the mod does not merge it silently; restore the original selection and verify recovery.
- [ ] **10. Device identity change:** clear only the mod's local identity in a disposable test profile or reinstall in a fresh profile; confirm existing generations are not accepted as if produced by the old identity.

## B. Transfer ordering, incompatibility, and errors

- [ ] **11. Manifest first:** pause Syncthing, transfer only a current manifest, reopen the receiver, and confirm it reports an incomplete package without modifying data. Transfer the matching payload, recheck, restart, and confirm it applies once.
- [ ] **12. Payload first:** repeat with only the payload first; behavior must be the same and no partial import may occur.
- [ ] **13. Truncated payload:** copy a shortened disposable payload with the matching manifest; confirm size/checksum failure, intact local data, preserved package, and no applied-generation advance.
- [ ] **14. Syncthing conflict:** create a harmless `sync-conflict` copy under the protocol directory; confirm both import and export stop with conflict guidance and no data loss.
- [ ] **15. Mindustry mismatch:** use different game builds on the two disposable profiles; confirm incompatibility is explicit and the receiver remains unchanged.
- [ ] **16. Mod/protocol mismatch and migration:** confirm a valid final 0.2.0 or 0.3.0-beta.1 package can be applied by 0.3.0-beta.2, then confirm an unknown mod version or different protocol is rejected without applying. Update both real devices before publishing a 0.3.0-beta.2 response.
- [ ] **17. Insufficient space:** on a disposable environment, restrict available space below what backup/import needs; confirm a space-specific error occurs before local replacement.
- [ ] **18. Backup failure:** make the selected backup destination unwritable or revoke it; confirm import does not start, the package remains pending, and local data stays intact.
- [ ] **19. Corrupt local state:** in a disposable profile, corrupt only the mod state; reopen and confirm safe fallback/recovery rather than destructive import or export.
- [ ] **20. Interrupted import:** terminate the process at each journal phase using an instrumented disposable build; reopen and confirm deterministic recovery or a blocked recovery message. Never perform this fault injection on real progress.
- [ ] **21. Failed-package retention:** generate more than five disposable failed imports and confirm only the newest five diagnostic packages remain; confirm successful pre-import backups retain the newest ten.

## C. Sector lifecycle and real ping-pong

- [ ] **22. Initial PC → Android:** make a PC sector change, save/close, wait for Syncthing, cold-start Android, and confirm import status plus a new verified Android pre-import backup.
- [ ] **23. Active sector:** import while the changed sector was the last active sector on the sender; open it on Android, wait through a normal autosave, return to menu, fully restart, and confirm it did not revert.
- [ ] **24. Inactive sector:** change a different sector, switch away before export, import it on the receiver, allow autosave, restart twice, and confirm it remains updated.
- [ ] **25. Android resume:** while Android remains in the background, let Syncthing deliver a new valid package. Resume without killing the process; confirm no live import occurs and the package remains pending with full-restart guidance. Then cold-start and verify import.
- [ ] **26. Hot mod install/update:** install, reload, or update the candidate in an already loaded game; confirm no import modifies live data and a full-restart message appears.
- [ ] **27. Android → PC:** modify a real Android sector, save/close normally, wait for Syncthing, cold-start PC, and verify the exact change plus a new verified PC pre-import backup.
- [ ] **28. Next PC autosave:** allow a normal PC autosave after item 27, fully restart PC, and verify the Android change remains.
- [ ] **29. PC response generation:** after applying Android's generation, make a distinct PC change and close normally. Inspect the new PC manifest and confirm its base generation equals the applied Android generation.
- [ ] **30. PC → Android response:** wait for Syncthing, cold-start Android, verify the PC response, allow autosave, restart, and confirm it remains.
- [ ] **31. Simultaneous changes:** from the same applied base, make different disposable changes on both devices before either applies the other. Confirm divergence is reported and neither side is overwritten.
- [ ] **32. Same-device package:** present a device with its own exported slot as the only candidate; confirm it is ignored and never imported.
- [ ] **33. Normal close:** verify a save-write event and normal close produce at most the intended next generation and respect the export-disabled switch.
- [ ] **34. Forced Android close:** force-stop during ordinary play before a completed save; confirm documentation/status does not claim a nonexistent export and existing shared generations stay valid.
- [ ] **35. Mod-added planet:** with a compatible content mod on both devices, change an inactive sector on its planet, complete a round trip, autosave, and restart twice. Confirm its sector info and campaign progress are preserved.
- [ ] **36. Backup restoration:** on both platforms, open the pre-import ZIP enough to verify archive integrity, then restore a disposable backup through Mindustry's Import Data action and confirm expected progress after restart.
- [ ] **37. Recovery messages:** trigger success, incomplete, checksum, permission, space, incompatibility, backup, conflict, and retry-valid states; verify each is understandable and actionable in English and Spanish.

## D. Offline choices and reconciliation

- [ ] On Android with the PC offline, try both choices on disposable divergent campaigns. Confirm the named source, restart Android, enter the selected sector and play offline. Repeat with Windows offline from Android.
- [ ] Cancel at the comparison and at the confirmation. Verify both campaigns and the publication sequence remain unchanged.
- [ ] Reconnect after playing on the selected branch. Verify that acknowledgement preserves the extra research and sector progress and that a later handoff carries it across.
- [ ] Choose opposite branches while disconnected. Reconnect and verify both local campaigns remain playable, both backups open and a new choice is required. Revise the choice from each platform in separate runs.
- [ ] Interrupt backup, local application, payload upload, manifest publication and acknowledgement. Check that retry resumes safely. Repeat with insufficient space, revoked permission and a changed branch after preview.
- [ ] Verify both languages on a narrow Android screen, including the list of changed saves, the named winner, the losing copy and offline status.

## Required evidence before stable release

Attach a sanitized QA report containing the checked items, versions, JAR SHA-256, backup archive verification, generation direction (without posting UUIDs), autosave/restart outcome, and any remaining limitation. Do not publish personal paths, folder-provider URIs, device IDs, generation IDs, or save contents.

The beta must not be described as stable until items 22–30, 35–37 pass on both target platforms.

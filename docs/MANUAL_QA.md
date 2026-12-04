# Manual QA checklist

This checklist is intentionally precise because automated tests cannot prove Mindustry's live in-memory sector behavior, Android lifecycle behavior, Syncthing delivery, or platform UI. Use disposable test progress or verified independent exports. Record the JAR SHA-256, Mindustry version, OS/Android version, and result for every run.

## Beta.5 physical acceptance · 2026-12-04

Windows and a Galaxy A55 running Android 16 used Mindustry 160.8 and the same 244610-byte universal JAR. Two clean builds produced SHA-256 `3b618c46835ad3676c48296eaa78b600bff193518b65b56447b0cc8c2aec5093`. The 44 automated tests passed on each of 159.7, 160.4 and 160.8.

- Save & Quit transferred the final sector from Windows to the closed phone. The phone verified that generation on cold start. A last change made in the Android sector just before Save & Quit reopened on Windows. Both peers exchanged receipts for the exact saves. The active sector and a sector on a mod-added planet reopened after two cold starts.
- Withholding the latest ZIP on either receiver kept the campaign intact and the delivery unconfirmed. Restoring the ZIP allowed verification. Resuming a live Android sector warned about the partial transfer; after it finished, the same process kept playing its local sector until a cold restart.
- With the test peers disconnected, the player postponed the comparison, cancelled confirmation and chose Android and PC in independent runs. Both original branches had verified backups. Progress made offline after choosing the PC branch survived reconnection. Android's native Import Data restored the losing PC branch and reopened its mod-added planet.
- Revoking the test folder grant produced a permission error. A blocked conflict-backup destination left both campaigns intact and explained the backup failure. Restoring the directory allowed the same choice to succeed.
- Both original profiles matched their independent pre-test inventories by relative filename and SHA-256 after handback. Android's original persisted folder grants and private backups were verified.

## Earlier beta.5 candidate · 2026-12-03

Two clean builds produced the same 244427-byte universal JAR with SHA-256 `dc1bce01421a7b3852843e66ef4b4b5668d83170be27af1abd1e04acd028c64b`. All 43 tests passed with Mindustry 159.7, 160.4 and 160.8. On Windows 159.7, Save & Quit published the final sector. Separate Syncthing services on Windows and an Android 14 emulator transferred it while Mindustry was closed on Android. On cold start, the Android client imported and reopened the sector with the expected change. The sector matched the Windows save and published ZIP byte for byte.

Isolated peers also exercised both partial arrival orders, offline choices, reconnection and confirmations for successive saves. Final physical results for the corrected build are recorded above.

## Physical campaign handoff · 2026-12-01

Windows and a Samsung Galaxy A55 running Android 16 used official Mindustry 160.5 and the same MinSync 0.3.0-beta.4 JAR (178903 bytes, SHA-256 `b03296554b3c11187b7c18dc458ba6a3b8206398d8ad17e60093f018160b8bcc`). Two isolated Syncthing nodes exchanged the campaign over USB. The target build remains 159.7. [Beta.4 Actions builds on `main`](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain+event%3Apush)

- On the phone, the Android folder picker granted access to isolated transfer and backup folders. On cold start the active Erekir sector matched the Windows publication byte for byte. The player changed the sector on Android, waited for a normal autosave and saved to the menu. Windows opened that change, autosaved a new one, and published a response based on the Android generation.
- The response arrived while the phone was in the background. Resuming the same process preserved its sector bytes and applied generation. Cold start imported the Windows response. Both the active Erekir sector and the inactive sector on a mod-added planet reopened with their expected progress after two restarts.
- All three pre-import ZIPs passed CRC verification. The Android return backup contained the preceding Android sector byte for byte. The Windows backup contained the earlier Windows sector marker.
- Hardware cases still open include installing via the game's importer, hot update, offline conflict choices on this JAR, permission loss and regrant, storage-full handling, restoring an exported ZIP through Import Data, and localized error and retry screens. The run used a separate backup folder. Exporting a backup from default private storage through the document picker still needs a phone test.

## Transport and recovery verification · beta.4

- Two independent Syncthing 2.1.7 processes transferred a real campaign between two disposable Windows profiles. The packaged coordinator ran as each role in turn. The receiver could choose an offline branch, play further, reconnect, and send its additional progress back. This included both devices starting offline with no shared history.
- Delivering only the manifest or only the payload kept the receiver's campaign intact. Completing the pair allowed exactly one import. Truncated payloads, same-size checksum errors and actual Syncthing conflict files also blocked import.
- On Windows, six locked-file failures exercised rollback and retention of ten pre-import backups and five failed packages. A separate JVM recovered each of the six instrumented transaction phases. A native client with missing recovery data displayed the recovery status.
- Mindustry 159.7 on Windows restored an exported campaign through Import Data without adopting the producer's sync settings. A fresh client exited without publishing an empty campaign. Native autosaves covered an Erekir sector and a content-mod planet.
- A Windows Syncthing node delivered the campaign files to an Android 7.1.1 emulator running a separate native Syncthing node. The in-game Android checks and the physical USB run are recorded separately from transport.
- In the Android 7.1.1 emulator, Mindustry 159.7 installed the candidate through its own mod importer and loaded it after a restart. Selecting the shared folder once in Android's document picker enabled sync. A cold start applied the Windows generation, retained a readable private backup and wrote the expected active-sector file.
- The same final JAR on Windows and emulated Android then completed a full round trip with the normal 60-second autosave interval. Both clients played Erekir, saved and returned to the menu. Android received the Windows response in the background, kept its loaded sector on resume and imported on cold start. After a second restart, the game opened the final Erekir sector and the inactive sector on a mod-added planet. All three pre-import ZIPs passed CRC checks, and the return backups contained the exact preceding sector from each device.
- In a separate run with late Android saves, the Android comparison identified both devices. The player selected the PC branch on Android, confirmed it and opened the chosen sector after restarting. Both branches had valid backups. Windows accepted the choice and Android acknowledged it over Syncthing.
- In the updated Windows client, the English and Spanish comparison showed exclusive research and expanded past five differing saves. Cancelling either dialog kept both branches. Withholding a decision backup before application made Recheck identify the local backup; Compare again reopened the choice.
- With both peers offline, the Windows 159.7 client selected the PC campaign in one run and the previously received Android campaign in another. Each cold restart opened the selected branch. Every primary save matched the corresponding verified conflict archive byte for byte. A separate Windows 160.8 client blocked a 159.7 package and preserved every campaign, shared file and backup hash through normal exit.

- First pairing with local research and a schematic but zero local sectors now prompts for a choice. With two independent Syncthing peers, retaining the local branch preserved both. A fresh Android settings sample did not trigger this prompt.
- The final Windows candidate also passed the native setup, cancel, link, settings, recovery export, installed-mod detail and local browser preview in English and Spanish. The unpacked Workshop package passed the native pre-publication check. Both exported recovery ZIPs passed CRC verification and retained every managed file outside settings byte for byte.

- With an unreadable local sync history, a native Windows client displayed the local-history error and exported a valid recovery ZIP while unlinked. The English and Spanish runs preserved the saved campaign files.

- In the Windows recovery menu, an interrupted pre-import ZIP and an incomplete conflict pair stayed hidden. A completed pair remained visible and an earlier verified campaign could still be exported in English and Spanish.

- On a FAT16 volume with room for one new backup, a JVM was killed halfway through the ZIP write and, separately, immediately before backup confirmation. The next cold start reclaimed only that device's interrupted copy and imported once. Two older verified backups and another device's pending ZIP and marker kept their hashes. All 20 previous saves were recoverable from the new backup.

The repeated storage tests used SHA-256 `b03296554b3c11187b7c18dc458ba6a3b8206398d8ad17e60093f018160b8bcc`. The first Android picker, import and private-backup check used the earlier locally built JAR with SHA-256 `345a770069528639d0af2788d3f47156e3e3104609fd3f529e24feaceb919865`.

To repeat a transport scenario, use an empty private working directory and a disposable campaign ZIP. Set `--sender` to `pc` or `android`. Use `offline-first` for two independent first publications, or `opposite-choices` to have both devices keep different branches while disconnected and reconcile after reconnecting. The harness starts its own loopback peers and leaves the files in the working directory for inspection.

```text
python tools/qa/syncthing_flow.py --work test-dir --game Mindustry.jar --mod MinSync-0.3.0-beta.4.jar --campaign test-campaign.zip --scenario offline-first --sender android
```

## Folder setup and listing verification · beta.3

- The Windows 159.7 client opened the native MinSync settings category in English and Spanish. Cancelling the folder picker preserved the unlinked state. Selecting a folder activated import and export, displayed the connected state and published inside the managed subfolder on exit.
- The same client exported a backup through the in-game action. With a test destination supplied to the file picker, the written ZIP matched the input byte for byte.
- The installed-mod detail and the native Mod Browser rendered the candidate metadata and icon using a local catalog entry. The unpacked Workshop build loaded on desktop and passed the game's folder and preview checks. These were local previews.
- The later beta.4 phone run covered folder grants, a cold restart and a handoff. Exporting a private pre-import backup through the Android document picker and repeating after revocation remain open.

## Preconditions

- Install the exact same candidate JAR and Mindustry build on both devices.
- On a fresh profile, choose a test folder already paired in Syncthing. Check that MinSync creates its own subfolder on first publication and stores backups locally without another picker.
- On upgrade, check that an existing direct sync folder, custom backup destination and disabled switches are preserved. Check that selecting its parent reuses the original history.
- Export a pre-import ZIP and both conflict copies through Campaign backups. Open the copies in a disposable profile.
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
- The later physical 160.5 run covered Android folder access, resume, a Syncthing round trip and an inactive mod-added sector. Permission revocation and retry remain open on the phone.

## A. Packaging, configuration, and localization

- [ ] **1. Clean build:** build from a clean checkout using only documented JDK/SDK inputs; confirm one versioned universal JAR is produced.
- [ ] **2. Windows install:** import that JAR through the Windows mod manager, restart, and confirm the mod loads without dependency or duplicate-mod errors.
- [ ] **3. Android install:** import the same JAR through Android's mod manager, fully restart, and confirm it loads.
- [ ] **4. English UI:** inspect every Auto Sync setting, status, error, conflict, permission, incompatibility, backup, retry, and confirmation string in English.
- [ ] **5. Spanish UI:** switch the game language and inspect the same surfaces in Spanish; no visible key or unintended English fallback may remain.
- [ ] **6. Folder validation:** verify storage/drive roots, overlapping selections, Mindustry-internal data, a synchronized backup folder, and an unwritable folder are rejected with actionable text.
- [ ] **7. Android permission persistence:** grant the shared folder (and any optional custom backup folder), fully force-stop/reopen twice, and confirm the selections remain usable.
- [ ] **8. Revoked SAF permission:** revoke one folder permission outside the game, reopen, and confirm the package remains pending with a permission-specific reselect/retry message.
- [ ] **9. Shared-root identity change:** point one device at a different empty shared folder and confirm the mod does not merge it silently; restore the original selection and verify recovery.
- [ ] **10. Device identity change:** clear only the mod's local identity in a disposable test profile or reinstall in a fresh profile; confirm existing generations are not accepted as if produced by the old identity.

## B. Transfer ordering, incompatibility, and errors

- [ ] **11. Manifest first:** pause Syncthing, transfer only a current manifest, reopen the receiver, and confirm it reports an incomplete package without modifying data. Transfer the matching payload, recheck, restart, and confirm it applies once.
- [ ] **12. Payload first:** repeat with only the payload first; behavior must be the same and no partial import may occur.
- [ ] **13. Truncated payload:** copy a shortened disposable payload with the matching manifest; confirm size/checksum failure, intact local data, preserved package, and no applied-generation advance.
- [ ] **14. Syncthing conflict:** create a harmless `sync-conflict` copy under the protocol directory; confirm both import and export stop with conflict guidance and no data loss.
- [ ] **15. Mindustry mismatch:** use different game builds on the two disposable profiles; confirm incompatibility is explicit and the receiver remains unchanged.
- [ ] **16. Mod/protocol mismatch and migration.** With matching game builds, import a valid final package from each supported earlier version (0.2.0 and 0.3.0-beta.1 through beta.3) into beta.4. Verify that an unknown mod version or unsupported protocol leaves the receiver unchanged. Update both test devices to beta.4 before sending a response.
- [x] **17. Insufficient space.** A disposable FAT16 backup volume returned ENOSPC during the ZIP write. MinSync classified the failure as insufficient space before replacement. All 20 local saves, the previous backup and the shared packages kept their hashes. After space became available, the import ran once. Android's physical storage provider still needs its own check.
- [ ] **18. Backup failure:** make the selected backup destination unwritable or revoke it; confirm import does not start, the package remains pending, and local data stays intact.
- [ ] **19. Corrupt local state:** in a disposable profile, corrupt only the mod state; reopen and confirm safe fallback/recovery rather than destructive import or export.
- [ ] **20. Interrupted import:** terminate the process at each journal phase using an instrumented disposable build; reopen and confirm deterministic recovery or a blocked recovery message. Never perform this fault injection on real progress.
- [ ] **21. Failed-package retention:** generate more than five disposable failed imports and confirm only the newest five diagnostic packages remain; confirm successful pre-import backups retain the newest ten.

## C. Sector lifecycle and real ping-pong

- [x] **22. Initial PC → Android:** make a PC sector change, save/close, wait for Syncthing, cold-start Android, and confirm import status plus a new verified Android pre-import backup.
- [ ] **23. Active sector:** import while the changed sector was the last active sector on the sender; open it on Android, wait through a normal autosave, return to menu, fully restart, and confirm it did not revert.
- [ ] **24. Inactive sector:** change a different sector, switch away before export, import it on the receiver, allow autosave, restart twice, and confirm it remains updated.
- [ ] **25. Android resume:** while Android remains in the background, let Syncthing deliver a new valid package. Resume without killing the process; confirm no live import occurs and the package remains pending with full-restart guidance. Then cold-start and verify import.
- [ ] **26. Hot mod install/update:** install, reload, or update the candidate in an already loaded game; confirm no import modifies live data and a full-restart message appears.
- [x] **27. Android → PC:** modify a real Android sector, save/close normally, wait for Syncthing, cold-start PC, and verify the exact change plus a new verified PC pre-import backup.
- [ ] **28. Next PC autosave:** allow a normal PC autosave after item 27, fully restart PC, and verify the Android change remains.
- [x] **29. PC response generation:** after applying Android's generation, make a distinct PC change and close normally. Inspect the new PC manifest and confirm its base generation equals the applied Android generation.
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

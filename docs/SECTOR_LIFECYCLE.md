# Sector and save lifecycle audit

This audit targets Mindustry **v159.7**, commit [`c9686eb5`](https://github.com/Anuken/Mindustry/tree/c9686eb5d0ae5dd47ee02c40f99f7d5018ccbc8c). Later builds require their own runtime QA.

## Confirmed load order

1. `ClientLauncher` constructs the mod manager early in initialization ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/ClientLauncher.java#L147-L179)). An enabled Java mod is instantiated through its no-argument constructor ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/mod/Mods.java#L1144-L1176)). Auto Sync therefore performs its cold-start import in the mod constructor.
2. Mindustry later calls content initialization ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/ClientLauncher.java#L185-L188)). `ContentLoader.init()` calls `Content.init()` for all content ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/core/ContentLoader.java#L103-L108)).
3. Each planet's `init()` loads its rules and stats, then calls `loadInfo()` for every sector ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/type/Planet.java#L447-L463)). `Sector.loadInfo()` reads `<planet-name>-s-<sector-id>-info` from settings ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/type/Sector.java#L101-L106)).
4. `Control` owns `Saves`, and its loading phase calls `saves.load()` ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/core/Control.java#L328-L346)). `Saves.load()` scans the save directory, creates `SaveSlot` instances, reads metadata, and associates sector saves ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/game/Saves.java#L64-L125)).
5. `ClientLoadEvent` fires only after application listeners and mod `init()` methods finish; `clientLoaded` is then set true ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/ClientLauncher.java#L230-L245)).

Consequently, a valid package applied by the mod constructor during a true cold start is on disk before `Sector.info` and the `Saves`/`SaveSlot` inventory are loaded.

## Why live import is unsafe

Once startup completes, `Sector.info`, save metadata, sector-to-slot associations, and possibly an active world already exist in memory. Mindustry's autosave loop writes the current slot again ([source](https://github.com/Anuken/Mindustry/blob/v159.7/core/src/mindustry/game/Saves.java#L204-L231)); sector operations also persist the in-memory `Sector.info`. Replacing only the files at that point leaves stale objects capable of rewriting the imported state.

This affects:

- the active sector, whose current `SaveSlot` may autosave over a replaced file;
- inactive sectors, whose already-loaded `Sector.info` can later be saved;
- newly explored sectors and campaign metadata;
- planets supplied by content mods, which follow the same planet/sector initialization path.

A delay cannot make those objects fresh. There is no clean public API that atomically unloads and reconstructs all campaign, sector, save, UI, and mod state. Simulating a restart or mutating selected fields would remain incomplete and version-fragile.

## Deterministic policy implemented

- Import is allowed only while `Vars.clientLoaded` is false during a real process cold start.
- If the mod is installed, updated, or loaded after the client is already initialized, no data is replaced. The generation remains pending and the user receives full-close/reopen guidance.
- Resuming an Android process does not reconstruct the mod and therefore does not import. A newly delivered Syncthing package waits for the next cold start.
- **Recheck pending import** validates availability, size, SHA-256, archive safety, lineage, version, and permissions without applying it. Successful validation still requires a full restart.
- Export and import are serialized, and export cannot run during transactional import.
- Campaign settings preservation recognizes the generic `<planet>-s-<number>-info` form and campaign/stat/last-sector keys rather than naming only vanilla planets.

## Scenario conclusions

| Scenario | Expected behavior |
| --- | --- |
| Cold start | Valid pending generation is backed up and applied before sectors and saves load. |
| Android resume | Check for new files before returning control to the sector. The player can continue locally or save and return to the menu. Import waits for a full process restart. |
| Hot install/update/reload | No import; show restart-required status. |
| Syncthing finishes while game is open | No live import or watcher-triggered replacement; next cold start consumes it. |
| Active sector | Safe only through the cold-start rule; otherwise deferred. |
| Inactive sectors | Loaded from imported settings during startup. The inactive mod-added sector also reopened on the Galaxy A55 after two restarts. |
| Next autosave | Normal autosaves preserved the incoming Erekir change during the 160.5 phone and Windows round trip. |
| Mod-added planets | Generic keys are imported and not restored from device-local settings; both devices still need identical content mods. |
| Forced close during import | Journal recovery finishes committed state or validates/restores the previous snapshot before clearing live managed data. |

## Test boundary

Automated tests prove the gate's supporting state, archive, transaction, and protocol behavior, but cannot prove Mindustry's complete runtime object graph. The active-sector, inactive-sector, next-autosave, Android-resume, hot-reload, and mod-added-planet cases in [MANUAL_QA.md](MANUAL_QA.md) are mandatory before a stable release.

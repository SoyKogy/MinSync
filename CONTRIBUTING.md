# Contributing

Thank you for helping improve MinSync, an independent fork of Mindustry Auto Sync.

## Before opening a change

- Search existing issues and use the bug or compatibility template where appropriate.
- Never attach private saves unless you have removed personal or unrelated data and explicitly accept publishing them.
- Remove filesystem paths, SAF URIs, Syncthing device IDs, and generation/device UUIDs from logs.
- Do not propose automatic conflict resolution that can discard either device's progress.

## Development requirements

- JDK 17.
- Android SDK with an installed platform and build tools that provide D8.
- The Android SDK path supplied through `ANDROID_HOME` or `ANDROID_SDK_ROOT`.

Build from a clean checkout:

```text
./gradlew clean verifyUniversalJar --no-daemon
```

This command runs the automated tests, builds the desktop classes and Android DEX, produces one universal JAR, and audits its structure. Dependencies are compile-only and must not be embedded in the final artifact.

## Change rules

- Keep diffs focused and preserve working custom behavior.
- Add a regression test for every reproducible protocol, archive, transaction, or state bug.
- Never use wall-clock time to decide which save wins.
- Never mark a generation applied until import, verification, and durable state persistence all succeed.
- Preserve the pending package when an import cannot safely complete.
- Keep visible text localized in English and Spanish. French may remain when the translation is complete.
- Do not add fixed user paths, device IDs, sample generation IDs, private logs, or local Syncthing configuration.
- Do not change a user's Syncthing installation or database.

## Testing a pull request

1. Run the clean verification task.
2. Review the JAR audit output.
3. Run the relevant cases in [docs/MANUAL_QA.md](docs/MANUAL_QA.md) on disposable or backed-up data.
4. For sector changes, test active, inactive, and mod-added planets, then allow an autosave and restart twice.
5. Report what was automated, what was exercised manually, and what remains untested.

All contributions are licensed under GPL-3.0. By contributing, you certify that you have the right to provide the work under that license.

# Release process

This document prepares a release; it does not authorize creating a remote, tag, release, upload, or Workshop publication.

## Pre-release gate

1. Confirm the version in `build.gradle`, `mod.hjson`, the manifest compatibility check, CI artifact path, and changelog all match.
2. Run the complete automated suite against the minimum supported Mindustry version.
3. Run the compile/test compatibility probe against every additional version mentioned in public documentation.
4. Complete every required real-device case in `docs/MANUAL_QA.md`, recording platform and game versions.
5. Confirm both devices use the exact same universal JAR.
6. Search all tracked/publicable files and the final JAR for private paths, IDs, test generations, logs, or credentials.
7. Review English and Spanish settings, status, errors, retry text, README, and Workshop text.

## Build the artifact

With JDK 17 and the Android SDK configured:

```text
./gradlew clean verifyUniversalJar --no-daemon
```

The expected artifact is:

```text
build/libs/MinSync-<version>.jar
```

Record its byte size and SHA-256. Inspect the ZIP entry list and confirm:

- exactly one `classes.dex` using DEX version 035;
- `mod.hjson`, `icon.png`, classes, and localization bundles are present;
- no duplicate entries;
- no bundled Mindustry, Arc, or Android SDK classes;
- no source, test, cache, path, log, or personal configuration artifacts.

## Publish only after explicit authorization

1. Create the remote under the confirmed owner and visibility.
2. Push the reviewed source and tags.
3. Create a prerelease for a beta or a normal release only after all gates pass.
4. Attach only the versioned universal JAR and its SHA-256 checksum file.
   For beta.5 use the tag `v0.3.0-beta.5` and asset `MinSync-0.3.0-beta.5.jar`. After publication, verify the bytes at `https://github.com/SoyKogy/MinSync/releases/download/v0.3.0-beta.5/MinSync-0.3.0-beta.5.jar` against the accepted SHA-256 before enabling that direct download in both READMEs.
5. Verify the issue links in `docs/WORKSHOP_DESCRIPTION.md`.
6. Import the attached release JAR through Mindustry's mod manager on Windows and Android; do not substitute a locally built file for this final check.
7. Publish to Workshop only after separate explicit authorization and a final preview of title, icon, description, links, and compatibility claims.

If any release validation fails, remove only the failed attempt's changes, identify the root cause, fix it with a focused patch, and repeat the affected gate.

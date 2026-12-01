# MinSync

[Español](README.es.md)

Play your Mindustry campaign on Windows or Android and carry it to the other device with Syncthing. Either device can start the campaign, keep its own progress or choose the other copy.

**Beta 0.3.0-beta.2 · Target game build 159.7.** Install the same game build, mod JAR and content mods on both devices. Keep an independent export of each campaign before pairing.

**Download the test build** from the latest successful [GitHub Actions run](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain). Sign in to GitHub, download the MinSync artifact and extract its JAR. Physical Android QA is still pending.

## Set it up once

1. In Mindustry, use **Settings → Game Data → Export Data** on each device.
2. Pair both devices in [Syncthing](https://syncthing.net/). Share a dedicated folder, such as `MindustrySync`, and wait until both copies are **Up to Date**.
3. Install the same universal JAR through **Mods → Import Mod** on both devices. Fully restart the game.
4. Open **Settings → MinSync**. Select the shared folder itself. The mod writes `pc/`, `android/` and the folder identity directly inside it. If you already have a working protocol folder, keep selecting that exact folder.
5. Select a separate local backup folder outside Syncthing and the game's data. On Android, allow permanent read and write access. Enable automatic import and export.
6. On the device with the campaign you want to send first, save and close the game. Wait for Syncthing, then start the other device. If it already has a campaign, compare the two before continuing.

## Switch devices

**Save and close → wait for Syncthing → start the other device.** Check **Settings → MinSync** before entering a sector. On Android, fully close the game when switching devices. Resuming a background session keeps the campaign already loaded in memory.

## When both campaigns changed

From the main menu, open **Settings → MinSync → Recheck pending import → Review campaigns**. The comparison shows recorded unlocks, save counts and the files that differ. When a save contains readable metadata, you can compare its wave and play time on each side. Consider the sectors and research you want to play. File dates and counts cannot tell you which branch you prefer.

| Your choice | What happens |
| --- | --- |
| **Keep this device** | Continue with the campaign on the device in your hand. |
| **Use remote save** | Continue with the complete copy already delivered by Syncthing. |
| **Cancel** | Close the comparison. Both campaigns remain available. |

Confirm the named campaign, then fully restart **this device**. Both copies are backed up first. You can play the chosen campaign offline, including on Android while your PC is away. A branch that has never arrived is unavailable for comparison.

When you reconnect, let Syncthing finish, restart the other device, allow its response to sync, then restart here. New play on the branch you chose is preserved when the matching response arrives. If both devices made opposite choices offline or either branch changed independently, the mod leaves the campaigns available for another comparison. Either device can revise its choice.

## If synchronization stops

| Status | What to do |
| --- | --- |
| Incomplete package or checksum error | Wait for Syncthing on both devices. Recheck from settings, then fully restart when the package is ready. |
| Incompatible version | Compare the game and mod versions on both devices, including the build that produced the pending package. A game update does not convert an older package. |
| Permission, backup or storage error | Reselect the original folders, grant write access or free space. Recheck before continuing. |
| Syncthing conflict file or unexpected device identity | Preserve the shared folder and both campaigns. Resolve the storage or device issue before retrying. Campaign choices are available only for valid, verified snapshots. |

## Backups and recovery

The local backup folder holds up to **10** pre-import ZIPs in `AutoSync/`, **5** failed imports in `FailedImports/`, and **5** conflict records in `Conflicts/` with the PC and Android copies. To restore a campaign, close both games, preserve any current progress, temporarily disable automatic sync, and use **Settings → Game Data → Import Data** with the chosen ZIP. Check the campaign before re-enabling sync.

## Compatibility and support

- A final package from 0.2.0 or 0.3.0-beta.1 can be read when its game build matches. Upgrade both devices before publishing a response. Conflict decisions use protocol 2.
- Compilation and automated tests also pass against 160.4 and 160.8. In-game testing here used 159.7. Linux and macOS are untested. iOS cannot load this Java mod.
- For a bug report include game and mod versions, platform, the visible status and the last handoff steps. Remove private paths and IDs. Use [GitHub Issues](https://github.com/SoyKogy/MinSync/issues) or contact **@SoyKogy** on Discord.
- For builds and validation see the [contributor guide](CONTRIBUTING.md), [QA checklist](docs/MANUAL_QA.md) and [release instructions](docs/RELEASING.md).

## AI authorship notice

> This fork was conceived, structured, and directed by SoyKogy, while its code and documentation were written entirely by AI. Unexpected bugs may exist. If you encounter any problem, please open a GitHub issue or contact @SoyKogy on Discord.

## Origin, credits, and license

This is an independent fork of [ascpial/MindustryAutoSync](https://github.com/ascpial/MindustryAutoSync), originally created by **ascpial**. Thank you to the original author for the project and its foundation. No pull request to the original repository is planned.

The project remains licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE). Modified versions must preserve the applicable copyright and license notices and provide the corresponding source under GPL-3.0.

# MinSync

[Español](README.es.md)

Play your Mindustry campaign on Windows or Android and carry it to the other device with Syncthing. Either device can start the campaign, keep its own progress or choose the other copy.

**MinSync 0.3.0-beta.4 · Target game build 159.7.** Install the same game build, mod JAR and content mods on both devices. Keep an independent export of each campaign before pairing.

**Download beta.4 from GitHub Actions.** Sign in to GitHub and open the latest successful push to `main`. Under **Artifacts**, download `MinSync-<commit>` and extract `MinSync-0.3.0-beta.4.jar` from the ZIP. Import that JAR on both devices. [Open the builds](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain+event%3Apush)

## Set it up once

If you already use Syncthing, keep your existing installation. For a first setup, install it on both devices. [Windows installer](https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest) · [Syncthing-Fork for Android](https://github.com/researchxxl/syncthing-android/releases/latest)

1. In Mindustry, use **Settings → Game Data → Export Data** on each device.
2. If the devices already share a Syncthing folder, use it. On a fresh setup, pair the devices in Syncthing, share one folder from either device and accept it on the other. You can choose where to keep it on each device. Wait for **Up to Date**. [Syncthing setup guide](https://docs.syncthing.net/intro/getting-started.html#configuring)
3. Install the same JAR on both through **Mods → Import Mod** and fully restart Mindustry.
4. On each device, open **Settings → MinSync → Link Syncthing folder** and select the shared folder. On Android, tap **Use this folder** and grant access so the folder remains available after a restart. If the picker only shows “Recent”, open its menu and choose **Show internal storage** when available. MinSync creates its subfolder and keeps backups on the device. When updating a linked installation, keep the existing folder and options.
5. On the source device, use **Save & Quit** in the sector. You can close Mindustry once the save is published. Let Syncthing transfer the files, then cold-start Mindustry on the other device and check your sector. In the beta.5 candidate, **Folder linked on this device** shows that setup is complete here. **First save received** appears once the receiver has verified a campaign. If both devices already had progress, **Review campaigns** opens in the menu. You can choose **Decide later** and return from Settings. In **Sync options** you can switch from opening the comparison automatically to showing a notice.

## Switch devices

In beta.5, set up **Settings → MinSync → Verify delivery** on both devices. Select the shared folder and the other device. With exporting enabled, the receiver can send confirmation when it opens Mindustry and verifies the exact save. In **Sync options** you can enable a brief notification for each received save.

**Save and close → wait for Syncthing → start the other device.** Check **Settings → MinSync** before entering a sector. On Android, fully close the game when switching devices. Resuming a background session keeps the campaign already loaded in memory.

## When both campaigns changed

When MinSync detects two different campaigns, open **Settings → MinSync → Review campaigns** from the main menu. If the other copy just arrived, tap **Recheck pending import**. Compare unlocks exclusive to each campaign, differing saves and, when available, wave and play time. The summary shows up to five differences of each kind. You can expand each campaign’s list or set **Sync options** to open the full lists every time.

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
| Syncthing on Android reports a `chmod` error | Enable **Ignore Permissions** for that shared folder in Syncthing and wait for **Up to Date**. |
| Incompatible version | Compare the game and mod versions on both devices, including the build that produced the pending package. A game update does not convert an older package. |
| Permission, backup or storage error | Reselect the original folders, grant write access or free space. Recheck before continuing. |
| A backup for a choice is missing | If **Compare again** appears, the choice is still pending. Discard it, review both campaigns and confirm again to create verified backups. |
| Syncthing conflict file or unexpected device identity | Preserve the shared folder and both campaigns. Resolve the storage or device issue before retrying. Campaign choices are available only for valid, verified snapshots. |

## Backups and recovery

Open **Settings → MinSync → Campaign backups** and choose a copy to export its ZIP. The local backup folder holds up to **10** pre-import ZIPs in `AutoSync/`, **5** failed imports in `FailedImports/`, and **5** conflict records in `Conflicts/` with the PC and Android copies. To restore a campaign, close both games, preserve any current progress, temporarily disable automatic sync, and use **Settings → Game Data → Import Data** with the chosen ZIP. Use the ZIP exported by beta.4 or later for this restore. It leaves sync paused. Check your sectors, then link the original folder when ready.

If you lose a device, you can export the copies already stored on the remaining device while the other one is offline. Both branch backups stay in their folder after you restore one. If you used a custom backup folder, select it again under **Sync options** to see those copies.

## Compatibility and support

- A final package from 0.2.0, 0.3.0-beta.1, 0.3.0-beta.2 or 0.3.0-beta.3 can be read when its game build matches. Upgrade both devices before publishing a response. Conflict decisions use protocol 2.
- Campaigns made a full round trip between Windows and emulated Android on 159.7, and between Windows and a Galaxy A55 running Android 16 on 160.5. The mod also builds and passes automated tests on 160.4 and 160.8. A Windows 160.8 client correctly blocked a 159.7 transfer. Linux and macOS are untested. iOS cannot load this Java mod.
- For a bug report include game and mod versions, platform, the visible status and the last handoff steps. Remove private paths and IDs. Use [GitHub Issues](https://github.com/SoyKogy/MinSync/issues) or contact **@SoyKogy** on Discord.
- For builds and validation see the [contributor guide](CONTRIBUTING.md), [QA checklist](docs/MANUAL_QA.md) and [release instructions](docs/RELEASING.md).

## AI authorship notice

> This fork was conceived, structured, and directed by SoyKogy, while its code and documentation were written entirely by AI. Unexpected bugs may exist. If you encounter any problem, please open a GitHub issue or contact @SoyKogy on Discord.

## Origin, credits, and license

This is an independent fork of [ascpial/MindustryAutoSync](https://github.com/ascpial/MindustryAutoSync), originally created by **ascpial**. Thank you to the original author for the project and its foundation. No pull request to the original repository is planned.

The project remains licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE). Modified versions must preserve the applicable copyright and license notices and provide the corresponding source under GPL-3.0.

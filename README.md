# MinSync

[Español](README.es.md)

Play your Mindustry campaign on Windows or Android and carry it to the other device with Syncthing. Either device can start the campaign, keep its own progress or choose the other copy.

**MinSync 0.3.0-beta.5 - Target game build 159.7.** Install the same game build, mod JAR and content mods on both devices. Keep an independent export of each campaign before pairing.

## Set it up once

In beta.5, open **Settings > MinSync > Set up from scratch** in Mindustry. You can follow all six steps from either device. If Syncthing is already installed, open it on both devices and continue with step 2.

### 1. Install Syncthing

**On Windows:**

1. Run the Syncthing installer for Windows. When it finishes, open the Syncthing web interface. [Windows installer](https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest)

**On Android:**

2. Install and open Syncthing-Fork. Start Syncthing and allow notifications to receive invitations. [Syncthing-Fork](https://github.com/researchxxl/syncthing-android/releases/latest)

### 2. Connect the devices

**On Windows:**

1. In the web interface, open Actions > Show ID. Leave the QR code on screen.

**On Android:**

2. In Syncthing-Fork, open Devices and tap +. Scan the PC's QR code or enter its ID.
3. Enter "My PC" in Device Name and confirm at the top right.

**On Windows:**

4. In the request that appears in Syncthing, click Add Device. Enter a name you will recognize for the phone and click Save. Wait until it shows as connected.

### 3. Share a folder

**On Windows:**

1. Click Add Folder. On the General tab, enter "MinSync" in Folder Label.
2. Leave Folder Group empty and keep the Folder ID that Syncthing generated.
3. For Folder Path, enter `~/MinSync` if it is new or empty, or choose another empty folder for transfers.
4. Open the Sharing tab. Check the box next to the name you gave the phone and click Save.

**On Android:**

5. In the Syncthing-Fork notification offering "MinSync", tap Accept.
6. Under Directory, create or select an empty MinSync folder in Documents in internal storage. Tap Use this folder and grant access. Back in Syncthing-Fork, keep the ID from the invitation and confirm at the top right.

### 4. Link the folder in Mindustry

**On Windows:**

1. Click "Choose that folder" in this guide, or "I already share a folder" under Settings > MinSync. Paste the Syncthing folder path or browse to it. Click Use this folder and check the path next to the check mark.

**On Android:**

2. Tap "Choose that folder" in this guide, or "I already share a folder" under Settings > MinSync. Open the folder you accepted (for example, Documents > MinSync), tap Use this folder and grant access.

Continue when both devices show "Folder linked on this device".

### 5. Send the first save

Use the device with the campaign you want to send as the source.

**On Windows:**

1. If sending from the PC, open your sector and choose Save and Quit in the pause menu. Check that MinSync reports the save was published.

**On Android:**

2. If sending from the phone, open your sector and choose Save and Quit in the pause menu. Check that MinSync reports the save was published.

Keep Syncthing running until the folder shows "Up to Date" on Windows and Android.

### 6. Check the received save

**On Windows:**

1. If receiving on the PC, close Mindustry and reopen it. In Settings > MinSync, look for "First save received".

**On Android:**

2. If receiving on the phone, fully close Mindustry and reopen it. In Settings > MinSync, look for "First save received".

If "Review campaigns" opens, review both copies or choose "Decide later". After receiving the campaign, open the sector to check your progress.

If you see an error or need the manual steps to install the mod, see the [troubleshooting and installation guide](docs/TROUBLESHOOTING.md).

## Switch devices

In beta.5, set up **Settings > MinSync > Set up delivery confirmation** on both devices. Select the shared folder and the other device. With exporting enabled, the receiver can send confirmation when it opens Mindustry and verifies the exact save. In **Sync options** you can enable a brief notification for each received save.

**Save and close > wait for Syncthing > start the other device.** Check **Settings > MinSync** before entering a sector. On Android, fully close the game when switching devices. Resuming a background session keeps the campaign already loaded in memory.

## When both campaigns changed

When MinSync detects two different campaigns, open **Settings > MinSync > Review campaigns** from the main menu. If the other copy just arrived, tap **Recheck pending import**. Compare unlocks exclusive to each campaign, differing saves and, when available, wave and play time. The summary shows up to five differences of each kind. You can expand each campaign's list or set **Sync options** to open the full lists every time.

| Your choice | What happens |
| --- | --- |
| **Keep the PC campaign** | Choose the PC's progress for both devices. |
| **Keep the Android campaign** | Choose the phone's progress for both devices. |
| **Decide later** | Close the comparison. Both campaigns remain available. |

Confirm the named campaign, then fully restart **this device**. Both copies are backed up first. You can play the chosen campaign offline, including on Android while your PC is away. A branch that has never arrived is unavailable for comparison.

When you reconnect, let Syncthing finish, restart the other device, allow its response to sync, then restart here. New play on the branch you chose is preserved when the matching response arrives. If both devices made opposite choices offline or either branch changed independently, the mod leaves the campaigns available for another comparison. Either device can revise its choice.

## If synchronization stops

[Find the message on your device and the steps to resolve it.](docs/TROUBLESHOOTING.md#if-synchronization-stops)

## Backups and recovery

Open **Settings > MinSync > Campaign backups** and choose a copy to export its ZIP. The local backup folder holds up to **10** pre-import ZIPs in `AutoSync/`, **5** failed imports in `FailedImports/`, and **5** conflict records in `Conflicts/` with the PC and Android copies. To restore a campaign, close both games, preserve any current progress, temporarily disable automatic sync, and use **Settings > Game Data > Import Data** with the chosen ZIP. Use the ZIP exported by beta.4 or later for this restore. It leaves sync paused. Check your sectors, then link the original folder when ready.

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

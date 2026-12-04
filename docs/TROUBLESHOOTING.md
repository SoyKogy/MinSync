# MinSync troubleshooting and installation

[Español](TROUBLESHOOTING.es.md) - [Back to the README](../README.md)

Look up your message under [sync problems](#if-synchronization-stops). If you do not have MinSync yet, go straight to [installing the mod](#install-the-mod-on-both-devices).

## If synchronization stops

| Status | What to do |
| --- | --- |
| Incomplete package or checksum error | Wait for Syncthing on both devices. Recheck from settings, then fully restart when the package is ready. |
| Syncthing on Android reports a `chmod` error | Enable **Ignore Permissions** for that shared folder in Syncthing and wait for **Up to Date**. |
| Incompatible version | Compare the game and mod versions on both devices, including the build that produced the pending package. A game update does not convert an older package. |
| Permission, backup or storage error | Reselect the original folders, grant write access or free space. Recheck before continuing. |
| A backup for a choice is missing | If **Compare again** appears, the choice is still pending. Discard it, review both campaigns and confirm again to create verified backups. |
| Syncthing conflict file or unexpected device identity | Preserve the shared folder and both campaigns. Resolve the storage or device issue before retrying. Campaign choices are available only for valid, verified snapshots. |

## Install the mod on both devices

**MinSync 0.3.0-beta.5 - Target game build 159.7.** Install the same game build, mod JAR and content mods on both devices. Keep an independent export of each campaign before pairing.

**Download the main branch build from GitHub Actions.** Sign in to GitHub and open the latest successful push to `main`. Under **Artifacts**, download `MinSync-<commit>` and extract `MinSync-0.3.0-beta.5.jar` from the ZIP. [Open the builds](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain+event%3Apush)

1. In Mindustry, use **Settings > Game Data > Export Data** on each device.
2. Install the same JAR on both through **Mods > Import Mod** and fully restart Mindustry.

In beta.5, open **Settings > MinSync > Set up from scratch** on both devices. The guide remembers each device's step. If you already share a folder, **I already share a folder** opens the picker directly.

## Set up synchronization manually

If you already use Syncthing, keep your existing installation. For a first setup, install it on both devices. [Windows installer](https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest) - [Syncthing-Fork for Android](https://github.com/researchxxl/syncthing-android/releases/latest)

1. If the devices already share a Syncthing folder, use it. On a fresh setup, pair the devices in Syncthing, share one folder from either device and accept it on the other. You can choose where to keep it on each device. Wait for **Up to Date**. [Syncthing setup guide](https://docs.syncthing.net/intro/getting-started.html#configuring)
2. On each device, open **Settings > MinSync > I already share a folder** and select the shared folder. On Android, tap **Use this folder** and grant access so the folder remains available after a restart. If the picker only shows "Recent", open its menu and choose **Show internal storage** when available. MinSync creates its subfolder and keeps backups on the device. When updating a linked installation, keep the existing folder and options.
3. On the source device, use **Save & Quit** in the sector. You can close Mindustry once the save is published. Let Syncthing transfer the files, then cold-start Mindustry on the other device and check your sector. In beta.5, **Folder linked on this device** shows that setup is complete here. **First save received** appears once the receiver has verified a campaign. If both devices already had progress, **Review campaigns** opens in the menu. You can choose **Decide later** and return from Settings. In **Sync options** you can switch from opening the comparison automatically to showing a notice.

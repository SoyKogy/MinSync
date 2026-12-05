package mas;

import arc.Core;
import arc.Settings;
import arc.files.Fi;
import mindustry.Vars;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConflictTests {
    @TempDir Path temporary;
    final Settings original = Core.settings;
    final boolean loaded = Vars.clientLoaded;
    Fi root;
    SyncStores.Opener opener = DesktopSyncStore::new;

    @BeforeEach void profiles() throws Exception {
        Vars.clientLoaded = false;
        root = new Fi(temporary.toFile());
        for (String role : new String[]{"pc", "android"}) {
            SyncCoordinator device = open(role);
            save(role);
            // Same Syncthing folder delivered to both devices before they went offline.
            root.child(role + "/shared/mas-root-id.txt").writeString("12345678-1234-4123-8123-123456789abc", false);
            assertNotNull(device.exportIfEnabled());
        }
        deliver("pc", "android");
        deliver("android", "pc");
    }

    @AfterEach void restore() { Core.settings = original; Vars.clientLoaded = loaded; }

    SyncCoordinator open(String role) throws IOException {
        Fi data = root.child(role + "/data");
        Core.settings = new Settings();
        Core.settings.setDataDirectory(data);
        Core.settings.setAutosave(false);
        Core.settings.load();
        Core.settings.put("mas-sync-location", root.child(role + "/shared").absolutePath());
        Core.settings.put("mas-backup-location", root.child(role + "/backup").absolutePath());
        Core.settings.put("mas-enable-import", true);
        Core.settings.put("mas-enable-export", true);
        return new SyncCoordinator(role, opener);
    }

    @Test void linksOneFolderAndProtectsExistingSettings() throws Exception {
        Core.settings = new Settings();
        Fi data = root.child("fresh/data"), shared = root.child("fresh/Syncthing");
        Core.settings.setDataDirectory(data);
        Core.settings.load();
        shared.child("Android").mkdirs();
        SyncCoordinator device = new SyncCoordinator("pc", opener);
        device.connect(shared.absolutePath());
        assertTrue(Core.settings.getBool("mas-enable-import"));
        assertTrue(Core.settings.getBool("mas-enable-export"));
        assertEquals("MinSync", Core.settings.getString("mas-sync-child"));
        Core.settings.put("lastBuild", 159);
        Core.settings.put("lastBuildString", "159.7");
        Core.settings.put("lastDirectory", root.child("downloads").absolutePath());
        assertNull(device.exportIfEnabled());
        assertFalse(shared.child("MinSync").exists());
        Fi syncedBackup = root.child("second-share");
        syncedBackup.child(".stfolder").mkdirs();
        syncedBackup.child("local").mkdirs();
        assertEquals("mas-backup-outside-sync", MindustryAutomaticSync.failureKey(
                assertThrows(IOException.class, () -> device.chooseBackup(syncedBackup.child("local").absolutePath()))));
        assertEquals("mas-backup-outside-sync", MindustryAutomaticSync.failureKey(
                assertThrows(IOException.class, () -> device.chooseBackup(shared.absolutePath()))));
        device.backupStore().writeString("AutoSync/example", "local only");
        assertTrue(data.child("minsync-backups/AutoSync/example").exists());
        save("new campaign");
        assertNotNull(device.exportIfEnabled());
        assertTrue(shared.child("MinSync/pc/slot-a.zip").exists());
        assertFalse(shared.child("AutoSync").exists());
        Core.settings.put("mas-enable-import", false);
        device.connect(shared.absolutePath());
        assertFalse(Core.settings.getBool("mas-enable-import"));
        Fi wrong = root.child("other");
        wrong.mkdirs();
        assertThrows(IOException.class, () -> device.connect(wrong.absolutePath()));
        assertEquals(shared.absolutePath(), Core.settings.getString("mas-sync-location"));
        device.connect(shared.child("MinSync").absolutePath());
        assertEquals("", Core.settings.getString("mas-sync-child"));
    }

    @Test void importsFirstCampaignAfterUsingTheFilePicker() throws Exception {
        Core.settings = new Settings();
        Core.settings.setDataDirectory(root.child("fresh/data"));
        Core.settings.load();
        Core.settings.put("lastDirectory", root.child("downloads").absolutePath());
        Fi shared = root.child("fresh/shared");
        new ExportManager().copyTree(root.child("pc/shared/pc"), shared.child("pc"));
        root.child("pc/shared/mas-root-id.txt").copyTo(shared.child("mas-root-id.txt"));
        SyncCoordinator device = new SyncCoordinator("android", opener);
        device.connect(shared.absolutePath());
        Core.settings.put("router-unlocked", true);
        assertThrows(SyncCoordinator.Divergence.class, device::importIfNeeded);
        Core.settings.remove("router-unlocked");
        assertTrue(device.importIfNeeded());
        assertEquals("pc", campaign().readString());
        assertFalse(device.importIfNeeded());
    }

    @Test void relinksLegacyFolderThroughItsParentAndKeepsCustomBackups() throws Exception {
        SyncCoordinator device = open("pc");
        Fi parent = root.child("legacy");
        new ExportManager().copyTree(root.child("pc/shared"), parent.child("AutoSync"));
        device.connect(parent.absolutePath());
        assertEquals("AutoSync", Core.settings.getString("mas-sync-child"));
        device.backupStore().writeString("example", "still custom");
        assertTrue(root.child("pc/backup/example").exists());
        new ExportManager().copyTree(root.child("pc/shared"), parent.child("MinSync"));
        assertThrows(IOException.class, () -> device.connect(parent.absolutePath()));
        assertEquals("AutoSync", Core.settings.getString("mas-sync-child"));
    }

    @Test void upgradeFinishesBetaTwoDecisionWithItsOriginalBackups() throws Exception {
        SyncCoordinator device = open("android");
        device.confirm(device.review(), "android");
        SyncState state = SyncState.load();
        SyncManifest staged = SyncManifest.fromJson(state.pendingDecision);
        staged.modVersion = "0.3.0-beta.2";
        state.pendingDecision = staged.toJson();
        state.save();
        device = open("android");
        assertThrows(IOException.class, () -> open("android").chooseBackup(""));
        assertTrue(device.importIfNeeded());
        assertEquals("android", campaign().readString());
    }

    void deliver(String from, String to) throws IOException {
        new ExportManager().copyTree(root.child(from + "/shared/" + from), root.child(to + "/shared/" + from));
    }

    Fi campaign() { return Core.settings.getDataDirectory().child("saves/sector-campaign.msav"); }
    void save(String text) { campaign().writeString(text, false); }

    @ParameterizedTest @CsvSource({"pc,pc","pc,android","android,android","android,pc"})
    void playsChosenBranchOfflineAndKeepsLaterSaves(String initiator, String winner) throws Exception {
        String peer = initiator.equals("pc") ? "android" : "pc";
        SyncCoordinator device = open(initiator);
        SyncCoordinator.Review comparison = device.review();
        assertEquals(1, comparison.local.saves);
        assertEquals(1, comparison.remote.saves);
        assertEquals("sector-campaign", comparison.local.changedSaves(comparison.local.differingSaves(comparison.remote), 5));
        device.confirm(comparison, winner);
        assertEquals(initiator, campaign().readString());
        assertThrows(IOException.class, () -> open(initiator).confirm(comparison, winner));
        device = open(initiator);
        assertTrue(device.importIfNeeded());
        assertEquals(winner, device.startupDecision.source);
        assertEquals("offer", device.startupDecision.phase);
        assertEquals(winner, campaign().readString());
        assertEquals(3, root.child(initiator + "/backup/Conflicts").list().length);
        device = open(initiator);
        save("continued-offline");
        device.markLocalDirty();
        assertNull(device.exportIfEnabled());

        deliver(initiator, peer);
        device = open(peer);
        assertTrue(device.importIfNeeded());
        assertEquals(winner, device.startupDecision.source);
        assertEquals("accept", device.startupDecision.phase);
        root.child(peer + "/shared/" + initiator + "/received.txt").writeString("old receipt", false);
        assertFalse(device.importIfNeeded());
        assertEquals("accept", device.startupDecision.phase);
        assertEquals(winner, campaign().readString());
        deliver(peer, initiator);
        device = open(initiator);
        assertTrue(device.importIfNeeded());
        assertEquals("continued-offline", campaign().readString());
        assertEquals(winner, device.startupDecision.source);
        assertEquals("done", device.startupDecision.phase);
        deliver(initiator, peer);
        device = open(peer);
        assertFalse(device.importIfNeeded());
        assertEquals("done", device.startupDecision.phase);
        device = open(initiator);
        assertFalse(device.importIfNeeded());
        assertNotNull(device.exportIfEnabled());
        deliver(initiator, peer);
        assertTrue(open(peer).importIfNeeded());
        assertEquals("continued-offline", campaign().readString());
    }

    @Test void oppositeOfflineDecisionsRequireAgreement() throws Exception {
        for (String role : new String[]{"pc", "android"}) {
            SyncCoordinator device = open(role);
            device.confirm(device.review(), role);
            assertTrue(open(role).importIfNeeded());
        }
        deliver("android", "pc");
        deliver("pc", "android");
        for (String role : new String[]{"pc", "android"}) {
            SyncCoordinator device = open(role);
            assertThrows(SyncCoordinator.Divergence.class, device::importIfNeeded);
            assertEquals(role, campaign().readString());
        }
        SyncCoordinator android = open("android");
        android.confirm(android.review(), "pc");
        assertTrue(open("android").importIfNeeded());
        deliver("android", "pc");
        assertTrue(open("pc").importIfNeeded());
        deliver("pc", "android");
        assertTrue(open("android").importIfNeeded());
        assertEquals("pc", campaign().readString());
    }

    @Test void disabledConfirmationStaysPendingUntilTheExactReceiptIsWritten() throws Exception {
        SyncCoordinator pc = open("pc");
        pc.confirm(pc.review(), "android");
        assertTrue(pc.importIfNeeded());
        deliver("pc", "android");
        SyncCoordinator android = open("android");
        Core.settings.put("mas-enable-export", false);
        assertTrue(android.importIfNeeded());
        assertEquals("queued-accept", android.startupDecision.phase);
        Core.settings.put("mas-enable-export", true);
        assertTrue(android.importIfNeeded());
        deliver("android", "pc");
        pc = open("pc");
        Core.settings.put("mas-enable-export", false);
        assertTrue(pc.importIfNeeded());
        assertEquals("android", pc.startupDecision.source);
        assertEquals("send-receipt", pc.startupDecision.phase);
        Core.settings.put("mas-enable-export", true);
        assertFalse(pc.importIfNeeded());
        assertEquals("done", pc.startupDecision.phase);
    }

    @Test void cancelAndStaleReviewPreserveBothBranches() throws Exception {
        SyncCoordinator device = open("android");
        String before = SyncState.file().readString();
        SyncCoordinator.Review cancelled = device.review();
        assertEquals(before, SyncState.file().readString());
        assertFalse(root.child("android/backup/Conflicts").exists());
        save("new local progress");
        assertThrows(IOException.class, () -> device.confirm(cancelled, "pc"));
        device.confirm(device.review(), "pc");
        save("played after confirming");
        assertThrows(IOException.class, open("android")::importIfNeeded);
        assertTrue(SyncState.load().pendingDecision.isEmpty());
        assertEquals("played after confirming", campaign().readString());
    }

    @ParameterizedTest @CsvSource({"Permission denied,mas-error-permission", "No space left on device,mas-error-space",
            "Backup unavailable,mas-error-backup", "Android document is not a folder: Conflicts,mas-error-backup"})
    void backupWriteFailureCannotStageDecision(String error, String expectedKey) throws Exception {
        fail("backup", "write", "Conflicts/", error);
        SyncCoordinator device = open("pc");
        SyncCoordinator.Review shown = device.review();
        IOException failure = assertThrows(IOException.class, () -> device.confirm(shown, "android"));
        assertEquals(expectedKey, MindustryAutomaticSync.failureKey(failure));
        assertTrue(SyncState.load().pendingDecision.isEmpty());
        assertEquals("pc", campaign().readString());
    }

    @Test void interruptedPublicationResumesWithoutReapplyingCampaign() throws Exception {
        SyncCoordinator device = open("pc");
        device.confirm(device.review(), "android");
        fail("shared", "writeString", "pc/slot-b.json", "Permission denied");
        assertThrows(IOException.class, open("pc")::importIfNeeded);
        assertTrue(SyncState.load().decisionApplied);
        assertEquals("android", campaign().readString());
        save("played while transfer paused");
        open("pc").markLocalDirty();
        opener = DesktopSyncStore::new;
        assertTrue(open("pc").importIfNeeded());
        assertEquals("played while transfer paused", campaign().readString());
        assertTrue(SyncState.load().localDirty);
    }

    @Test void acceptanceStaysAvailableUntilReceiptEvenAfterMorePlay() throws Exception {
        SyncCoordinator android = open("android");
        android.confirm(android.review(), "android");
        assertTrue(open("android").importIfNeeded());
        deliver("android", "pc");
        SyncCoordinator pc = open("pc");
        assertTrue(pc.importIfNeeded());
        for (int i = 0; i < 2; i++) {
            save("pc playing " + i);
            pc.markLocalDirty();
            assertNull(pc.exportIfEnabled());
        }
        deliver("pc", "android");
        android = open("android");
        Core.settings.put("campaign-research", "offline");
        assertTrue(android.importIfNeeded());
        assertEquals("offline", Core.settings.getString("campaign-research"));
        assertTrue(SyncState.load().localDirty);
        deliver("android", "pc");
        assertNotNull(open("pc").exportIfEnabled());
    }

    @Test void exportDisabledAllowsOfflineChoiceAndQueuesTransfer() throws Exception {
        SyncCoordinator android = open("android");
        android.confirm(android.review(), "pc");
        Core.settings.put("mas-enable-export", false);
        assertTrue(android.campaignNeedsCheck());
        assertTrue(android.importIfNeeded());
        assertEquals("queued-offer", android.startupDecision.phase);
        assertEquals("pc", android.startupDecision.source);
        assertEquals("pc", campaign().readString());
        assertFalse(android.campaignNeedsCheck());
        assertFalse(root.child("android/shared/android/slot-b.json").exists());
        Core.settings.put("mas-enable-export", true);
        assertTrue(android.importIfNeeded());
        assertFalse(android.campaignNeedsCheck());
        Fi path = root.child("android/shared/android/slot-b.json");
        SyncManifest offer = SyncManifest.fromJson(path.readString());
        offer.payloadSize++;
        assertThrows(IllegalArgumentException.class, () -> offer.validate("android", "slot-b.zip"));
    }

    @Test void crashAfterManifestCommitResumesWithoutSecondPublication() throws Exception {
        SyncCoordinator device = open("android");
        device.confirm(device.review(), "pc");
        fail("shared", "readString", "android/slot-b.json", "Permission denied");
        assertThrows(IOException.class, open("android")::importIfNeeded);
        Fi path = root.child("android/shared/android/slot-b.json");
        String committed = path.readString();
        opener = DesktopSyncStore::new;
        assertTrue(open("android").importIfNeeded());
        assertEquals(committed, path.readString());
        assertTrue(SyncState.load().pendingDecision.isEmpty());
    }

    @Test void relinkingAfterNativeRestoreReviewsTheRecoveredBranchInsteadOfPublishingAnOldChoice() throws Exception {
        SyncCoordinator android = open("android");
        android.confirm(android.review(), "pc");
        Core.settings.put("mas-enable-export", false);
        assertTrue(android.importIfNeeded());
        save("restored Android");
        Core.settings.remove("mas-sync-location");
        android.connect(root.child("android/shared").absolutePath());
        assertTrue(SyncState.load().pendingDecision.isEmpty());
        assertThrows(SyncCoordinator.Divergence.class, android::validatePendingImport);
        assertEquals("restored Android", campaign().readString());
        assertFalse(root.child("android/shared/android/slot-b.json").exists());
    }

    @Test void newerIncompleteSlotNeverOffersAnOlderCampaign() throws Exception {
        SyncCoordinator device = open("android");
        SyncCoordinator.Review shown = device.review();
        Fi newer = root.child("android/shared/pc/slot-b.json");
        SyncManifest next = SyncManifest.fromJson(shown.peer.toJson());
        next.producerSequence++;
        next.payloadName = "slot-b.zip";
        next.generationId = java.util.UUID.randomUUID().toString();
        newer.writeString(next.toJson(), false);
        assertThrows(IOException.class, device::review);
        assertThrows(IOException.class, () -> device.confirm(shown, "pc"));
        assertTrue(SyncState.load().pendingDecision.isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = {"pc", "android"})
    void senderRecoversOnlyItsSelectedReceiversColdReceipt(String sender) throws Exception {
        String receiver = sender.equals("pc") ? "android" : "pc";
        DeliveryConnection selected = new DeliveryConnection();
        selected.folder = "campaign";
        selected.receiver = receiver;
        assertNull(open(sender).checkDelivery(selected, sender));
        SyncCoordinator peer = open(receiver);
        assertThrows(SyncCoordinator.Divergence.class, peer::validatePendingImport);
        selected.receiver = sender;
        peer.checkDelivery(selected, receiver);
        assertFalse(java.util.Arrays.stream(root.child(receiver + "/shared/" + receiver).list())
                .anyMatch(f -> f.name().startsWith("delivery-")));
        assertThrows(SyncCoordinator.Divergence.class, peer::importIfNeeded);
        Core.settings.put("mas-enable-export", false);
        peer.checkDelivery(selected, receiver);
        assertFalse(java.util.Arrays.stream(root.child(receiver + "/shared/" + receiver).list())
                .anyMatch(f -> f.name().startsWith("delivery-")));
        Core.settings.put("mas-enable-export", true);
        peer.checkDelivery(selected, receiver);
        deliver(receiver, sender);
        selected.receiver = receiver;
        SyncCoordinator reopened = open(sender);
        assertEquals(SyncState.load().latestExportGeneration, reopened.checkDelivery(selected, sender).publication.generationId);
        selected.receiver = "different-device";
        assertNull(reopened.checkDelivery(selected, sender));
        selected.receiver = receiver;
        selected.folder = "different-folder";
        assertNull(reopened.checkDelivery(selected, sender));
    }

    @ParameterizedTest @ValueSource(strings = {"pc", "android"})
    void coldStartRejectsPublicationReplacedDuringCopy(String receiver) throws Exception {
        String sender = receiver.equals("pc") ? "android" : "pc";
        Fi shared = root.child(receiver + "/shared/" + sender);
        SyncManifest newer = SyncManifest.fromJson(shared.child("slot-a.json").readString());
        newer.generationId = java.util.UUID.randomUUID().toString();
        newer.producerSequence++;
        intercept("shared", "read", sender + "/slot-a.zip", () -> shared.child("slot-a.json").writeString(newer.toJson(), false));
        SyncCoordinator device = open(receiver);
        String before = SyncState.load().appliedGeneration;
        assertEquals("mas-error-incomplete", MindustryAutomaticSync.failureKey(assertThrows(IOException.class, device::importIfNeeded)));
        assertEquals(before, SyncState.load().appliedGeneration);
        assertEquals(receiver, campaign().readString());
    }

    @Test void missingLosingBackupBlocksColdCommit() throws Exception {
        SyncCoordinator pc = open("pc");
        pc.confirm(pc.review(), "pc");
        Fi conflicts = root.child("pc/backup/Conflicts");
        for (Fi file : conflicts.list()) if (file.name().endsWith("-android.zip")) assertTrue(file.delete());
        assertEquals("mas-error-decision-backup", MindustryAutomaticSync.failureKey(
                assertThrows(IOException.class, pc::validatePendingImport)));
        assertThrows(IOException.class, open("pc")::importIfNeeded);
        assertEquals("pc", campaign().readString());
        assertFalse(root.child("pc/shared/pc/slot-b.json").exists());
        assertTrue(pc.canReconsider());
        pc.reconsider();
        pc.confirm(pc.review(), "android");
        assertTrue(pc.validatePendingImport());
        assertEquals("pc", campaign().readString());
        assertTrue(open("pc").importIfNeeded());
        assertEquals("android", campaign().readString());
    }

    @Test void comparesEqualUnlockCountsAndShowsChangesBeyondThePreview() throws Exception {
        open("pc");
        Core.settings.put("first-unlocked", true);
        CampaignReview first = CampaignReview.local();
        Core.settings.remove("first-unlocked");
        Core.settings.put("second-unlocked", true);
        for (int i = 1; i <= 6; i++) campaign().sibling("sector-" + i + ".msav").writeString("test", false);
        CampaignReview second = CampaignReview.local();
        assertEquals(first.unlocks, second.unlocks);
        assertEquals("first", first.exclusiveUnlocks(second).first());
        assertEquals("second", second.exclusiveUnlocks(first).first());
        assertFalse(second.changedSaves(second.differingSaves(first), 5).contains("sector-6"));
        assertTrue(second.changedSaves(second.differingSaves(first), 6).contains("sector-6"));
    }

    @Test void backupsRemainReadableWithoutValidLocalHistory() throws Exception {
        open("pc").backupStore().writeString("AutoSync/sample", "preserved");
        Fi state = SyncState.file(), fallback = state.sibling(state.name() + ".bak");
        String valid = state.readString();
        fallback.writeString(valid, false);
        state.writeString("{broken", false);
        assertEquals(SyncState.fromJson(valid).deviceId, SyncState.load().deviceId);
        fallback.writeString("{broken", false);
        assertEquals("mas-error-local-state", MindustryAutomaticSync.failureKey(assertThrows(IOException.class, SyncState::load)));
        assertTrue(state.delete());
        assertEquals("mas-error-local-state", MindustryAutomaticSync.failureKey(assertThrows(IOException.class, SyncState::load)));
        Core.settings.remove("mas-sync-location");
        assertEquals("preserved", SyncCoordinator.configuredBackups(opener).readString("AutoSync/sample"));
    }

    @ParameterizedTest @ValueSource(strings = {"sector", "research", "schematic"})
    void freshProfileWithCampaignRequiresChoiceAndHotRecoveryDefers(String progress) throws Exception {
        root = root.child("new-pair");
        SyncCoordinator first = open("android");
        save("android");
        assertNotNull(first.exportIfEnabled());
        new ExportManager().copyTree(root.child("android/shared"), root.child("pc/shared"));
        SyncCoordinator pc = open("pc");
        if (progress.equals("sector")) save("existing pc campaign");
        if (progress.equals("research")) Core.settings.put("copper-wall-unlocked", true);
        if (progress.equals("schematic")) Core.settings.getDataDirectory().child("schematics/first.msch").writeString("design", false);
        Core.settings.forceSave();
        String original = CampaignReview.local().fingerprint;
        assertThrows(SyncCoordinator.Divergence.class, pc::importIfNeeded);
        Core.settings.getDataDirectory().child("mas-transaction/journal.txt").writeString("APPLYING", false);
        Vars.clientLoaded = true;
        assertThrows(IOException.class, () -> open("pc"));
        assertEquals(original, CampaignReview.local().fingerprint);
    }

    void fail(String folder, String method, String path, String message) {
        intercept(folder, method, path, () -> { throw new IOException(message); });
    }

    interface StoreAction { void run() throws IOException; }

    void intercept(String folder, String method, String path, StoreAction action) {
        opener = location -> {
            SyncStore real = new DesktopSyncStore(location);
            if (!location.endsWith(folder)) return real;
            return (SyncStore)Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{SyncStore.class}, (proxy, call, args) -> {
                if (call.getName().equals(method) && args[0].toString().startsWith(path)) action.run();
                try { return call.invoke(real, args); }
                catch (InvocationTargetException e) { throw e.getCause(); }
            });
        };
    }
}

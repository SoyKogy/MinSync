package mas;

import arc.Core;
import arc.Settings;
import arc.files.Fi;
import mindustry.Vars;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class CoreTests {
    @TempDir
    Path temporary;

    @Test
    void indexEvidenceRequiresTheSelectedReceiverAndBothMatchingVersions() {
        String entry = "{name:'pc/slot-a.zip',type:'FILE_INFO_TYPE_FILE',size:27,numBlocks:1,blocksHash:'expected',"
                + "deleted:false,invalid:false,ignored:false,mustRescan:false,version:['peer:3']}";
        String response = "{local:" + entry + ",global:" + entry + ",availability:[{id:'peer',fromTemporary:false}]}";
        java.util.function.Predicate<String> advertised = json -> DeliveryPublication.matches(
                new arc.util.serialization.JsonReader().parse(json.replace('\'', '"')),
                "pc/slot-a.zip", 27, 1, "expected", "peer");
        assertTrue(advertised.test(response));
        assertTrue(advertised.test(response.replace("pc/slot", "pc\\\\slot")));
        for (String changed : new String[]{
                response.replace("id:'peer'", "id:'other'"), response.replace("fromTemporary:false", "fromTemporary:true"),
                response.replaceFirst("peer:3", "peer:1"), response.replaceFirst("expected", "earlier"),
                response.replaceFirst("mustRescan:false", "mustRescan:true"), response.replace("slot-a.zip", "slot-b.zip")}) {
            assertFalse(advertised.test(changed));
        }
    }

    @Test
    void reusedSlotBlockHashesMatchThePublishedBytes() throws IOException {
        int blockSize = 256 * 1024;
        byte[] contents = new byte[blockSize + 1];
        contents[blockSize] = 42;
        byte[] first = Hashing.sha256().digest(Arrays.copyOf(contents, blockSize));
        byte[] last = Hashing.sha256().digest(new byte[]{42});
        java.security.MessageDigest blocks = Hashing.sha256();
        blocks.update(first);
        String expected = java.util.Base64.getEncoder().encodeToString(blocks.digest(last));
        String sha = Hashing.digest(new ByteArrayInputStream(contents)).sha256;
        assertEquals(expected, DeliveryPublication.blocksHash(new ByteArrayInputStream(contents), contents.length, sha, 2));
        contents[blockSize] = 41;
        assertNull(DeliveryPublication.blocksHash(new ByteArrayInputStream(contents), contents.length, sha, 2));
    }

    @Test
    void deliveryAuthorizationStaysOutsideTheCampaignAndCanBeRemoved() throws Exception {
        Settings previous = Core.settings;
        boolean android = Vars.android;
        var profile = new Settings() {
            void finishBackups() throws InterruptedException {
                executor.shutdown();
                assertTrue(executor.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS));
            }
        };
        try {
            Vars.android = false;
            Core.settings = profile;
            Fi data = new Fi(temporary.resolve("profile").toFile());
            Core.settings.setDataDirectory(data);
            Core.settings.load();
            DeliveryConnection connection = new DeliveryConnection();
            connection.key = java.util.UUID.randomUUID().toString();
            connection.receiver = "test-receiver";
            connection.save();
            assertEquals(connection.key, DeliveryConnection.load().key);
            Fi archive = new Fi(temporary.resolve("archive.zip").toFile());
            Core.settings.put("lastBuild", 159);
            new ExportManager().createArchive(archive);
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(archive.file())) {
                for (ZipEntry entry : java.util.Collections.list(zip.entries())) {
                    assertFalse(entry.getName().startsWith("mas-private/"));
                    try (java.io.InputStream in = zip.getInputStream(entry)) {
                        assertFalse(new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains(connection.key));
                    }
                }
            }
            connection.endpoint = "https://example.invalid";
            assertThrows(IOException.class, () -> connection.get("system/status"));
            DeliveryConnection.disconnect();
            assertTrue(DeliveryConnection.load().key.isEmpty());
        } finally {
            Core.settings = previous;
            Vars.android = android;
            profile.finishBackups();
        }
    }

    @Test
    void exitConfirmationRequiresFreshMetadataAndTheCompletePrimaryStream() throws IOException {
        Fi primary = new Fi(temporary.resolve("sector.msav").toFile());
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(
                new java.util.zip.DeflaterOutputStream(primary.write(false)))) {
            out.write(mindustry.io.SaveIO.header);
            out.writeInt(mindustry.io.SaveIO.getVersion().version);
            out.writeInt(15);
            out.writeShort(1);
            out.writeUTF("rules");
            out.writeUTF("null");
            out.write(new byte[32768]);
        }
        var before = mindustry.io.SaveIO.getMeta(primary);
        var after = mindustry.io.SaveIO.getMeta(primary);
        assertFalse(LocalSectorSave.confirmed(primary, before, before));
        assertTrue(LocalSectorSave.confirmed(primary, before, after));
        after.tags.put("wave", "2");
        assertFalse(LocalSectorSave.confirmed(primary, before, after));
        after.tags.remove("wave");
        primary.copyTo(mindustry.io.SaveIO.backupFileFor(primary));
        byte[] bytes = primary.readBytes();
        primary.writeBytes(Arrays.copyOf(bytes, bytes.length - 4));
        assertFalse(LocalSectorSave.confirmed(primary, before, after));
        primary.delete();
        assertFalse(LocalSectorSave.confirmed(primary, before, after));
    }

    @Test
    void hashesAndCopiesWithoutChangingData() throws Exception {
        byte[] source = "abc".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Hashing.Result result = Hashing.copy(new ByteArrayInputStream(source), output);
        assertEquals(3, result.size);
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256);
        assertArrayEquals(source, output.toByteArray());
        assertThrows(IOException.class, () -> Hashing.copy(new ByteArrayInputStream(source), new ByteArrayOutputStream(), 2));

        DesktopSyncStore store = new DesktopSyncStore(temporary.toString());
        store.writeString("large.json", "12345");
        assertThrows(IOException.class, () -> store.readString("large.json", 4));
    }

    @Test
    void preservesLocalSettingsWithoutOverwritingAnyPlanetProgress() {
        assertTrue(ExportManager.shouldPreserveLocalSetting("volume"));
        assertFalse(ExportManager.shouldPreserveLocalSetting("serpulo-s-30-info"));
        assertFalse(ExportManager.shouldPreserveLocalSetting("future-modded-planet-s-412-info"));
        assertFalse(ExportManager.shouldPreserveLocalSetting("future-modded-planet-campaign-rules"));
        assertFalse(ExportManager.shouldPreserveLocalSetting("future-modded-planet-last-sector"));
    }

    @Test
    void classifiesActionableFailures() {
        assertEquals("mas-error-permission", MindustryAutomaticSync.failureKey(new IOException("Permission denied")));
        assertEquals("mas-error-space", MindustryAutomaticSync.failureKey(new IOException("No space left on device")));
        assertEquals("mas-error-space", MindustryAutomaticSync.failureKey(new IOException("ENOSPC")));
        assertEquals("mas-error-conflict", MindustryAutomaticSync.failureKey(new IOException("Sync conflict")));
        assertEquals("mas-error-file-conflict", MindustryAutomaticSync.failureKey(new IOException("Syncthing conflict detected.")));
        assertEquals("mas-error-incompatible", MindustryAutomaticSync.failureKey(new IOException("Protocol version mismatch")));
        assertEquals("mas-error-checksum", MindustryAutomaticSync.failureKey(new IOException("Checksum mismatch")));
        assertEquals("mas-error-incomplete", MindustryAutomaticSync.failureKey(new IOException("Payload is incomplete")));
        assertEquals("mas-original-folder", MindustryAutomaticSync.failureKey(new IOException("The Auto Sync folder identity is missing. Restore the original folder.")));
        assertEquals("mas-error-backup", MindustryAutomaticSync.failureKey(new IOException("Backup failed")));
    }

    @Test
    void hidesAnInterruptedBackupUntilVerificationFinishes() {
        String name = "pre-import-1700000000000-12345678-1234-4123-8123-123456789abc.zip";
        arc.struct.Seq<String> files = arc.struct.Seq.with(name);
        assertTrue(SyncCoordinator.completedBackup(name, files));
        files.add(name + ".pending.json");
        assertFalse(SyncCoordinator.completedBackup(name, files));
        assertFalse(SyncCoordinator.completedBackup(name + ".pending.json", files));
    }

    @Test
    void keepsMetadataAndTranslationsAligned() throws Exception {
        List<String> base = bundleKeys(Path.of("assets", "bundles", "bundle.properties"));
        List<String> spanish = bundleKeys(Path.of("assets", "bundles", "bundle_es.properties"));
        List<String> french = bundleKeys(Path.of("assets", "bundles", "bundle_fr.properties"));
        assertEquals(new HashSet<>(base).size(), base.size());
        assertEquals(new HashSet<>(spanish).size(), spanish.size());
        assertEquals(new HashSet<>(french).size(), french.size());
        assertEquals(new HashSet<>(base), new HashSet<>(spanish));
        assertEquals(new HashSet<>(base), new HashSet<>(french));

        String metadata = Files.readString(Path.of("mod.hjson"));
        assertTrue(metadata.contains("version: " + SyncCoordinator.modVersion));
        assertTrue(metadata.contains("minGameVersion: \"159.7\""));
    }

    @Test
    void validatesAndRoundTripsManifest() {
        SyncManifest manifest = validManifest();
        SyncManifest restored = SyncManifest.fromJson(manifest.toJson());
        restored.validate("pc", "slot-a.zip");
        assertEquals(manifest.generationId, restored.generationId);

        restored.generationId = "../escape";
        assertThrows(IllegalArgumentException.class, () -> restored.validate("pc", "slot-a.zip"));

        SyncManifest incompatible = validManifest();
        incompatible.protocolVersion++;
        assertDoesNotThrow(() -> incompatible.validateEnvelope("pc", "slot-a.zip"));
        assertThrows(IllegalArgumentException.class, () -> incompatible.validate("pc", "slot-a.zip"));

        SyncManifest oversized = validManifest();
        oversized.payloadSize = SyncManifest.maxPayloadSize + 1;
        assertThrows(IllegalArgumentException.class, () -> oversized.validate("pc", "slot-a.zip"));

        assertTrue(SyncCoordinator.isSupportedModVersion("0.2.0"));
        assertTrue(SyncCoordinator.supportsDecisionRecords("0.3.0-beta.4"));
        assertTrue(SyncCoordinator.isSupportedModVersion(SyncCoordinator.modVersion));
        assertFalse(SyncCoordinator.isSupportedModVersion("0.1.0"));
    }

    @Test
    void validatesArchiveScopePathsCaseAndCompleteness() throws Exception {
        ExportManager manager = new ExportManager();
        Map<String, byte[]> valid = completeScope();
        valid.put("saves/test.msav", new byte[]{4, 5, 6});
        assertDoesNotThrow(() -> manager.validateArchive(zip("valid.zip", valid)));

        Map<String, byte[]> traversal = completeScope();
        traversal.put("saves/..", new byte[]{2});
        assertThrows(IOException.class, () -> manager.validateArchive(zip("traversal.zip", traversal)));

        Map<String, byte[]> collision = completeScope();
        collision.put("maps/Foo.msav", new byte[]{1});
        collision.put("maps/foo.msav", new byte[]{2});
        assertThrows(IOException.class, () -> manager.validateArchive(zip("collision.zip", collision)));

        Map<String, byte[]> missingScope = new LinkedHashMap<>();
        missingScope.put("settings.bin", new byte[]{1});
        assertThrows(IOException.class, () -> manager.validateArchive(zip("missing.zip", missingScope)));

        Path truncated = zip("truncated.zip", completeScope()).file().toPath();
        byte[] bytes = Files.readAllBytes(truncated);
        Files.write(truncated, Arrays.copyOf(bytes, bytes.length - 20));
        assertThrows(IOException.class, () -> manager.validateArchive(new Fi(truncated.toFile())));
    }

    @Test
    void enforcesLineageDirtyStateAndStoreConfinement() throws Exception {
        SyncState state = new SyncState();
        state.appliedGeneration = "33333333-3333-4333-8333-333333333333";
        state.lastRemoteProducerId = "11111111-1111-4111-8111-111111111111";
        state.lastRemoteBase = SyncManifest.genesis;
        state.lastRemoteSequence = 1;
        SyncManifest next = validManifest();
        next.producerSequence = 2;
        next.generationId = "44444444-4444-4444-8444-444444444444";
        assertTrue(SyncCoordinator.isSafeSupersession(state, next));
        state.localDirty = true;
        assertFalse(SyncCoordinator.isSafeSupersession(state, next));

        String corrupt = new SyncState().toJson().replaceFirst("[0-9a-f]{8}-[0-9a-f-]{27,}", "not-a-uuid");
        assertThrows(IllegalArgumentException.class, () -> SyncState.fromJson(corrupt));

        SyncState legacy = SyncState.fromJson("{\"deviceId\":\"11111111-1111-4111-8111-111111111111\","
                + "\"syncRootId\":\"22222222-2222-4222-8222-222222222222\",\"producerSequence\":2,"
                + "\"latestExportGeneration\":\"33333333-3333-4333-8333-333333333333\","
                + "\"latestExportBase\":\"GENESIS\"}");
        assertEquals(3, legacy.stateVersion);
        assertEquals(SyncManifest.genesis, legacy.appliedGeneration);
        assertEquals("", legacy.lastRemoteGeneration);

        DesktopSyncStore store = new DesktopSyncStore(temporary.toString());
        assertThrows(IOException.class, () -> store.exists("../escape.zip"));
        assertThrows(IOException.class, () -> store.exists("pc/../escape.zip"));
    }

    @Test
    void appliesAndRecoversImportsTransactionally() throws Exception {
        Settings originalSettings = Core.settings;
        Fi originalData = Vars.dataDirectory;
        Fi originalSaves = Vars.saveDirectory;
        Fi originalMaps = Vars.customMapDirectory;
        Fi originalSchematics = Vars.schematicDirectory;
        Fi originalAssets = Vars.assetCacheDirectory;
        try {
            Fi data = new Fi(temporary.resolve("profile").toFile());
            Settings settings = new Settings();
            settings.setDataDirectory(data);
            settings.setAutosave(false);
            Core.settings = settings;
            Vars.dataDirectory = data;
            Vars.saveDirectory = data.child("saves");
            Vars.customMapDirectory = data.child("maps");
            Vars.schematicDirectory = data.child("schematics");
            Vars.assetCacheDirectory = data.child("assetCache");
            settings.load();

            writeProfile("old");
            settings.put("device-local", "old");
            settings.forceSave();

            writeProfile("new");
            settings.put("device-local", "new");
            Fi incoming = new Fi(temporary.resolve("incoming.zip").toFile());
            ExportManager manager = new ExportManager();
            manager.createArchive(incoming);

            writeProfile("old");
            settings.put("device-local", "old");
            settings.forceSave();

            SyncState previous = new SyncState();
            SyncState target = previous.copy();
            target.appliedGeneration = "55555555-5555-4555-8555-555555555555";
            new ImportTransaction(manager).apply(incoming, previous, target);
            assertEquals("new", Vars.saveDirectory.child("marker.txt").readString());
            assertEquals("old", settings.getString("device-local"));
            assertEquals(target.appliedGeneration, SyncState.load().appliedGeneration);

            Fi transaction = data.child("mas-transaction");
            manager.createArchive(data, transaction.child("previous.zip"));
            SyncState rollbackState = SyncState.load();
            rollbackState.appliedGeneration = "66666666-6666-4666-8666-666666666666";
            transaction.child("previous-state.json").writeString(rollbackState.toJson(), false);
            transaction.child("journal.txt").writeString("APPLYING", false);
            Vars.saveDirectory.child("marker.txt").writeString("broken", false);
            new ImportTransaction(manager).recoverIfRequired();
            assertEquals("new", Vars.saveDirectory.child("marker.txt").readString());
            assertEquals(rollbackState.appliedGeneration, SyncState.load().appliedGeneration);

            SyncState completedState = rollbackState.copy();
            completedState.appliedGeneration = "77777777-7777-4777-8777-777777777777";
            transaction.mkdirs();
            transaction.child("target-state.json").writeString(completedState.toJson(), false);
            transaction.child("journal.txt").writeString("DATA_APPLIED", false);
            Vars.saveDirectory.child("marker.txt").writeString("completed", false);
            new ImportTransaction(manager).recoverIfRequired();
            assertEquals("completed", Vars.saveDirectory.child("marker.txt").readString());
            assertEquals(completedState.appliedGeneration, SyncState.load().appliedGeneration);

            transaction.mkdirs();
            manager.createArchive(data, transaction.child("previous.zip"));
            transaction.child("previous-state.json").writeString(completedState.toJson(), false);
            transaction.child("target-state.json").writeString("{broken", false);
            transaction.child("journal.txt").writeString("DATA_APPLIED", false);
            writeProfile("interrupted");
            settings.put("device-local", "imported");
            settings.forceSave();
            assertThrows(IOException.class, () -> new ImportTransaction(manager).recoverIfRequired());
            assertEquals("completed", Vars.saveDirectory.child("marker.txt").readString());
            assertEquals("old", settings.getString("device-local"));

            transaction.child("previous.zip").writeString("partial", false);
            transaction.child("journal.txt").writeString("ROLLED_BACK", false);
            new ImportTransaction(manager).recoverIfRequired();
            assertEquals("completed", Vars.saveDirectory.child("marker.txt").readString());

            transaction.mkdirs();
            transaction.child("previous-state.json").writeString(completedState.toJson(), false);
            transaction.child("journal.txt").writeString("APPLYING", false);
            Vars.saveDirectory.child("marker.txt").writeString("must-survive", false);
            assertThrows(IOException.class, () -> new ImportTransaction(manager).recoverIfRequired());
            assertEquals("must-survive", Vars.saveDirectory.child("marker.txt").readString());

            transaction.child("journal.txt").writeString("UNKNOWN", false);
            assertThrows(IOException.class, () -> new ImportTransaction(manager).recoverIfRequired());
            assertEquals("must-survive", Vars.saveDirectory.child("marker.txt").readString());

            SyncState preservedBackup = completedState.copy();
            preservedBackup.appliedGeneration = "88888888-8888-4888-8888-888888888888";
            SyncState.file().sibling("mas-state.json.bak").writeString(preservedBackup.toJson(), false);
            SyncState.file().writeString("{broken", false);
            completedState.save();
            assertEquals(preservedBackup.appliedGeneration,
                    SyncState.fromJson(SyncState.file().sibling("mas-state.json.bak").readString()).appliedGeneration);
        } finally {
            Core.settings = originalSettings;
            Vars.dataDirectory = originalData;
            Vars.saveDirectory = originalSaves;
            Vars.customMapDirectory = originalMaps;
            Vars.schematicDirectory = originalSchematics;
            Vars.assetCacheDirectory = originalAssets;
        }
    }

    @Test
    void completesPcPingPongAndBlocksUnsafeRemoteHistory() throws Exception {
        Settings originalSettings = Core.settings;
        Fi originalData = Vars.dataDirectory;
        Fi originalSaves = Vars.saveDirectory;
        Fi originalMaps = Vars.customMapDirectory;
        Fi originalSchematics = Vars.schematicDirectory;
        Fi originalAssets = Vars.assetCacheDirectory;
        boolean originalAndroid = Vars.android;
        try {
            Fi data = new Fi(temporary.resolve("pc-profile").toFile());
            Fi syncRoot = new Fi(temporary.resolve("sync").toFile());
            Fi backupRoot = new Fi(temporary.resolve("backups").toFile());
            Settings settings = new Settings();
            settings.setDataDirectory(data);
            settings.setAutosave(false);
            Core.settings = settings;
            Vars.android = false;
            Vars.dataDirectory = data;
            Vars.saveDirectory = data.child("saves");
            Vars.customMapDirectory = data.child("maps");
            Vars.schematicDirectory = data.child("schematics");
            Vars.assetCacheDirectory = data.child("assetCache");
            settings.load();
            settings.put("mas-sync-location", syncRoot.absolutePath());
            settings.put("mas-backup-location", backupRoot.absolutePath());
            settings.put("mas-enable-export", true);
            settings.put("mas-enable-import", false);
            settings.forceSave();
            writeProfile("pc-1");

            SyncCoordinator coordinator = new SyncCoordinator();
            Fi sector = data.child("saves/sector-test.msav");
            sector.writeString("autosave", false);
            LocalSectorSave autosave = new LocalSectorSave(sector);
            sector.writeString("last change", false);
            SyncCoordinator publisher = coordinator;
            assertThrows(IOException.class, () -> publisher.exportIfEnabled(autosave));
            assertFalse(syncRoot.child("pc/slot-a.json").exists());
            String pcGeneration = coordinator.exportIfEnabled(new LocalSectorSave(sector));
            assertTrue(coordinator.stillPublished(coordinator.exitPublication));
            DeliveryPublication published = coordinator.exitPublication;
            String originalText = published.manifest.toJson();
            String formatted = "\n" + originalText + "\n";
            assertArrayEquals(formatted.getBytes(StandardCharsets.UTF_8), published.publishedManifestBytes(formatted));
            assertNull(published.publishedManifestBytes(originalText.replace(published.manifest.generationId, "old")));
            DesktopSyncStore store = new DesktopSyncStore(syncRoot.absolutePath());
            assertTrue(store.exists("mas-root-pc.txt"));
            assertFalse(coordinator.campaignNeedsCheck());

            SyncState interruptedExport = SyncState.load();
            interruptedExport.producerSequence = 0;
            interruptedExport.latestExportGeneration = "";
            interruptedExport.latestExportBase = "";
            interruptedExport.localDirty = false;
            interruptedExport.save();
            SyncState.markDirty();
            settings.put("mas-enable-import", true);
            coordinator = new SyncCoordinator();
            assertFalse(coordinator.importIfNeeded());
            assertFalse(SyncState.hasDirtyMarker());
            assertFalse(SyncState.load().localDirty);
            assertEquals(pcGeneration, coordinator.exportIfEnabled(new LocalSectorSave(sector)));
            DeliveryPublication beforeChange = coordinator.exitPublication;

            settings.put("mas-enable-export", false);
            writeProfile("pc-disabled-change");
            coordinator.markLocalDirty();
            assertNull(coordinator.exportIfEnabled());
            assertFalse(store.exists("pc/slot-b.json"));
            assertFalse(store.exists("pc/slot-b.zip"));
            settings.put("mas-enable-export", true);
            pcGeneration = coordinator.exportIfEnabled();
            assertFalse(coordinator.stillPublished(beforeChange));

            store.writeString("pc/slot-a.sync-conflict-test.json", "{}");
            assertThrows(IOException.class, coordinator::exportIfEnabled);
            store.delete("pc/slot-a.sync-conflict-test.json");

            writeProfile("android-1");
            Fi androidArchive = new Fi(temporary.resolve("android.zip").toFile());
            ExportManager manager = new ExportManager();
            manager.createArchive(androidArchive);
            Hashing.Result androidHash;
            try (java.io.InputStream input = androidArchive.read()) {
                androidHash = Hashing.digest(input);
            }
            writeProfile("pc-disabled-change");

            SyncManifest android = validManifest();
            android.producerRole = "android";
            android.producerId = "99999999-9999-4999-8999-999999999999";
            android.generationId = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
            android.baseGenerationId = pcGeneration;
            android.payloadSize = androidHash.size;
            android.sha256 = androidHash.sha256;
            android.modVersion = "0.2.0";

            manager.copyTree(androidArchive, syncRoot.child("android/slot-a.zip"));
            assertEquals("mas-error-incomplete", MindustryAutomaticSync.failureKey(
                    assertThrows(IOException.class, coordinator::campaignNeedsCheck)));
            assertThrows(IOException.class, coordinator::importIfNeeded);
            android.producerId = SyncState.load().deviceId;
            store.writeString("android/slot-a.json", android.toJson());
            assertThrows(IOException.class, coordinator::importIfNeeded);

            store.delete("android/slot-a.zip");
            android.producerId = "99999999-9999-4999-8999-999999999999";
            store.writeString("android/slot-a.json", android.toJson());
            assertThrows(IOException.class, coordinator::importIfNeeded);
            manager.copyTree(androidArchive, syncRoot.child("android/slot-a.zip"));
            SyncStore backups = new DesktopSyncStore(backupRoot.absolutePath());
            String orphan = "AutoSync/pre-import-1700000000000-" + android.generationId + ".zip";
            String other = orphan.replace("1700000000000", "1700000000001");
            backups.writeString(orphan, "partial");
            backups.writeString(orphan + ".pending.json", "{\"device\":\"" + SyncState.load().deviceId + "\"}");
            backups.writeString(other, "other device's copy");
            backups.writeString(other + ".pending.json", "{\"device\":\"" + android.producerId + "\"}");
            assertTrue(coordinator.importIfNeeded());
            assertFalse(coordinator.campaignNeedsCheck());
            assertEquals("android-1", Vars.saveDirectory.child("marker.txt").readString());
            assertFalse(backups.exists(orphan));
            assertFalse(backups.exists(orphan + ".pending.json"));
            assertEquals("other device's copy", backups.readString(other));
            assertTrue(backups.exists(other + ".pending.json"));
            assertEquals(3, backups.list("AutoSync").size);

            writeProfile("pc-2");
            coordinator.markLocalDirty();

            SyncManifest divergent = SyncManifest.fromJson(android.toJson());
            divergent.payloadName = "slot-b.zip";
            divergent.producerSequence = 2;
            divergent.generationId = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb";
            manager.copyTree(androidArchive, syncRoot.child("android/slot-b.zip"));
            store.writeString("android/slot-b.json", divergent.toJson());
            assertThrows(IOException.class, coordinator::importIfNeeded);
            SyncCoordinator blocked = coordinator;
            byte[] previousZip = syncRoot.child("pc/slot-a.zip").readBytes();
            String previousManifest = store.readString("pc/slot-a.json");
            assertThrows(IOException.class, () -> blocked.exportIfEnabled(new LocalSectorSave(sector)));
            assertArrayEquals(previousZip, syncRoot.child("pc/slot-a.zip").readBytes());
            assertEquals(previousManifest, store.readString("pc/slot-a.json"));
            store.delete("android/slot-b.json");
            store.delete("android/slot-b.zip");

            String secondPcGeneration = coordinator.exportIfEnabled();

            SyncManifest incompatible = SyncManifest.fromJson(android.toJson());
            incompatible.payloadName = "slot-b.zip";
            incompatible.producerSequence = 2;
            incompatible.generationId = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb";
            incompatible.baseGenerationId = secondPcGeneration;
            incompatible.protocolVersion++;
            store.writeString("android/slot-b.json", incompatible.toJson());
            assertThrows(IOException.class, coordinator::importIfNeeded);

            SyncManifest split = SyncManifest.fromJson(android.toJson());
            split.payloadName = "slot-b.zip";
            split.sha256 = "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff";
            store.writeString("android/slot-b.json", split.toJson());
            assertThrows(IOException.class, coordinator::importIfNeeded);

            SyncState.file().delete();
            SyncState.file().sibling("mas-state.json.bak").delete();
            SyncCoordinator stateLost = new SyncCoordinator();
            assertThrows(IOException.class, stateLost::exportIfEnabled);
        } finally {
            Core.settings = originalSettings;
            Vars.android = originalAndroid;
            Vars.dataDirectory = originalData;
            Vars.saveDirectory = originalSaves;
            Vars.customMapDirectory = originalMaps;
            Vars.schematicDirectory = originalSchematics;
            Vars.assetCacheDirectory = originalAssets;
        }
    }

    private SyncManifest validManifest() {
        SyncManifest manifest = new SyncManifest();
        manifest.producerRole = "pc";
        manifest.producerId = "11111111-1111-4111-8111-111111111111";
        manifest.producerSequence = 1;
        manifest.generationId = "22222222-2222-4222-8222-222222222222";
        manifest.baseGenerationId = SyncManifest.genesis;
        manifest.payloadName = "slot-a.zip";
        manifest.payloadSize = 123;
        manifest.sha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        manifest.mindustryBuild = MindustryAutomaticSync.gameVersion();
        manifest.modVersion = SyncCoordinator.modVersion;
        return manifest;
    }

    private Map<String, byte[]> completeScope() {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("settings.bin", new byte[]{1, 2, 3});
        entries.put("saves/", new byte[0]);
        entries.put("maps/", new byte[0]);
        entries.put("schematics/", new byte[0]);
        entries.put("assetCache/", new byte[0]);
        return entries;
    }

    private List<String> bundleKeys(Path path) throws IOException {
        return Files.readAllLines(path).stream()
                .map(String::trim)
                .filter(line -> !line.isEmpty() && !line.startsWith("#") && line.contains("="))
                .map(line -> line.substring(0, line.indexOf('=')).trim())
                .collect(java.util.stream.Collectors.toList());
    }

    private Fi zip(String name, Map<String, byte[]> entries) throws Exception {
        Path file = temporary.resolve(name);
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file.toFile()))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return new Fi(file.toFile());
    }

    private void writeProfile(String marker) {
        for (String name : new String[]{"saves", "maps", "schematics", "assetCache"}) {
            Fi directory = Core.settings.getDataDirectory().child(name);
            directory.mkdirs();
            directory.child("marker.txt").writeString(marker, false);
        }
    }
}

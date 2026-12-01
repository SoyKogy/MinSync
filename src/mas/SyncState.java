package mas;

import arc.Core;
import arc.files.Fi;
import arc.util.serialization.Json;
import arc.util.serialization.JsonWriter;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class SyncState {
    public int stateVersion = 3;
    public String deviceId = UUID.randomUUID().toString();
    public String syncRootId = "";
    public long producerSequence;
    public String appliedGeneration = SyncManifest.genesis;
    public String latestExportGeneration = "";
    public String latestExportBase = "";
    public String lastRemoteProducerId = "";
    public String lastRemoteBase = "";
    public long lastRemoteSequence;
    public String lastRemoteGeneration = "";
    public long lastRemotePayloadSize;
    public String lastRemoteSha256 = "";
    public String nextSlot = "a";
    public boolean localDirty;
    public String pendingDecision = "";
    public String reviewedPeer = "";
    public boolean decisionApplied;
    public String selectedProgress = "";
    public String syncedProgress = "";

    static Fi file() {
        return Core.settings.getDataDirectory().child("mas-state.json");
    }

    private static Fi dirtyFile() {
        return Core.settings.getDataDirectory().child("mas-local-dirty");
    }

    static boolean hasDirtyMarker() {
        return dirtyFile().exists();
    }

    static void markDirty() throws IOException {
        writeFile(dirtyFile(), "dirty");
        syncFile(dirtyFile());
    }

    static void clearDirty() throws IOException {
        Fi marker = dirtyFile();
        if (marker.exists() && !marker.delete()) throw new IOException("Cannot clear the local progress marker.");
    }

    static SyncState load() throws IOException {
        Fi target = file();
        Fi backup = target.sibling(target.name() + ".bak");
        if (!target.exists()) {
            if (backup.exists()) return fromJson(backup.readString());
            return new SyncState();
        }
        try {
            return fromJson(target.readString());
        } catch (RuntimeException invalidTarget) {
            if (backup.exists()) {
                try {
                    return fromJson(backup.readString());
                } catch (RuntimeException invalidBackup) {
                    invalidTarget.addSuppressed(invalidBackup);
                }
            }
            throw new IOException("Auto Sync state is corrupted. No new identity was generated.", invalidTarget);
        }
    }

    static SyncState fromJson(String value) {
        SyncState state = new Json().fromJson(SyncState.class, value);
        if (state == null) throw new IllegalArgumentException("Empty Auto Sync state.");
        state.validate();
        return state;
    }

    String toJson() {
        Json json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
        return json.prettyPrint(this);
    }

    SyncState copy() {
        return fromJson(toJson());
    }

    void save() throws IOException {
        Fi target = file();
        Fi temporary = target.sibling(target.name() + ".tmp");
        Fi backup = target.sibling(target.name() + ".bak");
        writeFile(temporary, toJson());
        fromJson(temporary.readString());

        if (target.exists()) {
            boolean validTarget;
            try {
                fromJson(target.readString());
                validTarget = true;
            } catch (RuntimeException ignored) {
                validTarget = false;
            }
            if (!validTarget) {
                if (!target.delete()) throw new IOException("Cannot remove corrupted Auto Sync state.");
            } else {
                if (backup.exists() && !backup.delete()) throw new IOException("Cannot replace Auto Sync state backup.");
                if (!target.file().renameTo(backup.file())) {
                    copyFile(target, backup);
                    if (!target.delete()) throw new IOException("Cannot rotate previous Auto Sync state.");
                }
            }
        }

        if (!temporary.file().renameTo(target.file())) {
            try {
                copyFile(temporary, target);
                fromJson(target.readString());
                temporary.delete();
            } catch (Throwable failure) {
                target.delete();
                if (backup.exists()) backup.file().renameTo(target.file());
                if (failure instanceof IOException) throw (IOException) failure;
                throw new IOException("Cannot publish Auto Sync state.", failure);
            }
        }
        fromJson(target.readString());
        syncFile(target);
    }

    String expectedRemoteBase() {
        return latestExportGeneration.isEmpty() ? appliedGeneration : latestExportGeneration;
    }

    private void validate() {
        if (pendingDecision.isEmpty() != reviewedPeer.isEmpty() || (decisionApplied && pendingDecision.isEmpty()))
            throw new IllegalArgumentException("Incomplete conflict decision.");
        if (!pendingDecision.isEmpty()) {
            SyncManifest pending = SyncManifest.fromJson(pendingDecision);
            if (pending.protocolVersion != 2 || !pending.decisionId().equals(pending.generationId)
                    || !deviceId.equals(pending.producerId)) throw new IllegalArgumentException("Invalid pending decision.");
            SyncManifest.fromJson(reviewedPeer);
        }
        if (stateVersion != 3) throw new IllegalArgumentException("Unsupported Auto Sync state version.");
        requireUuid(deviceId, "deviceId");
        if (syncRootId == null) throw new IllegalArgumentException("Missing sync root identity.");
        if (appliedGeneration == null || appliedGeneration.isEmpty()) throw new IllegalArgumentException("Missing applied generation.");
        requireGeneration(appliedGeneration, true, "appliedGeneration");
        requireGeneration(latestExportGeneration, false, "latestExportGeneration");
        requireGeneration(latestExportBase, true, "latestExportBase");
        if (!latestExportGeneration.isEmpty() && (latestExportBase == null || latestExportBase.isEmpty())) {
            throw new IllegalArgumentException("Missing latest export base.");
        }
        if (latestExportGeneration.isEmpty() != latestExportBase.isEmpty()) {
            throw new IllegalArgumentException("Incomplete latest export state.");
        }
        if (!latestExportGeneration.isEmpty() && !latestExportBase.equals(appliedGeneration)) {
            throw new IllegalArgumentException("Latest export base does not match applied generation.");
        }
        if (!lastRemoteProducerId.isEmpty()) requireUuid(lastRemoteProducerId, "lastRemoteProducerId");
        requireGeneration(lastRemoteBase, true, "lastRemoteBase");
        if (!lastRemoteProducerId.isEmpty() && (lastRemoteBase == null || lastRemoteBase.isEmpty() || lastRemoteSequence <= 0)) {
            throw new IllegalArgumentException("Incomplete remote state.");
        }
        if (lastRemoteProducerId.isEmpty() && (!lastRemoteBase.isEmpty() || lastRemoteSequence != 0)) {
            throw new IllegalArgumentException("Incomplete remote identity.");
        }
        if (!lastRemoteGeneration.isEmpty()) {
            requireGeneration(lastRemoteGeneration, false, "lastRemoteGeneration");
            if (lastRemoteProducerId.isEmpty() || lastRemotePayloadSize <= 0 || lastRemoteSha256 == null
                    || !lastRemoteSha256.matches("[0-9a-f]{64}")) {
                throw new IllegalArgumentException("Incomplete remote revision fingerprint.");
            }
        } else if (lastRemotePayloadSize != 0 || (lastRemoteSha256 != null && !lastRemoteSha256.isEmpty())) {
            throw new IllegalArgumentException("Incomplete remote revision fingerprint.");
        }
        if (producerSequence < 0 || lastRemoteSequence < 0) throw new IllegalArgumentException("Invalid Auto Sync sequence.");
        if (producerSequence == 0 && !latestExportGeneration.isEmpty()) throw new IllegalArgumentException("Invalid local export state.");
        if (!nextSlot.equals("a") && !nextSlot.equals("b")) throw new IllegalArgumentException("Invalid Auto Sync slot.");
    }

    private static void requireGeneration(String value, boolean allowGenesis, String name) {
        if (value == null || value.isEmpty()) return;
        if (allowGenesis && SyncManifest.genesis.equals(value)) return;
        requireUuid(value, name);
    }

    private static void requireUuid(String value, String name) {
        try {
            UUID.fromString(value);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid " + name + ".", e);
        }
    }

    private static void copyFile(Fi source, Fi destination) throws IOException {
        destination.parent().mkdirs();
        try (FileInputStream input = new FileInputStream(source.file()); FileOutputStream output = new FileOutputStream(destination.file())) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            output.getFD().sync();
        }
    }

    private static void writeFile(Fi destination, String value) throws IOException {
        destination.parent().mkdirs();
        try (FileOutputStream output = new FileOutputStream(destination.file())) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
            output.getFD().sync();
        }
    }

    private static void syncFile(Fi file) throws IOException {
        try (FileOutputStream output = new FileOutputStream(file.file(), true)) {
            output.getFD().sync();
        }
    }
}

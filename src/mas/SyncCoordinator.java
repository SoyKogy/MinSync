package mas;

import arc.Core;
import arc.files.Fi;
import arc.struct.Seq;
import arc.util.Log;
import mindustry.Vars;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class SyncCoordinator {
    static final String modVersion = "0.3.0-beta.5";
    private static final String rootMarker = "mas-root-id.txt";

    private final ExportManager archives = new ExportManager();
    private final ImportTransaction transaction = new ImportTransaction(archives);
    private final String role;
    private final String remoteRole;
    private final SyncStores.Opener stores;
    private SyncState state;
    volatile DeliveryPublication exitPublication;
    private SyncManifest verifiedAtStartup;
    static final class DecisionNotice {
        final String source, phase, generation;

        DecisionNotice(String source, String phase, String generation) {
            this.source = source;
            this.phase = phase;
            this.generation = generation;
        }
    }

    DecisionNotice startupDecision;

    private void describeDecision(SyncManifest manifest, String phase) {
        startupDecision = new DecisionNotice(manifest.decision.endsWith("-pc") ? "pc" : "android", phase, manifest.generationId);
    }

    SyncCoordinator() throws IOException {
        this(Vars.android ? "android" : "pc");
    }

    SyncCoordinator(String role) throws IOException {
        this(role, SyncStores::open);
    }

    SyncCoordinator(String role, SyncStores.Opener stores) throws IOException {
        this.stores = stores;
        this.role = role;
        remoteRole = "pc".equals(role) ? "android" : "pc";
        transaction.recoverIfRequired();
        state = SyncState.load();
        if (SyncState.hasDirtyMarker() && !state.localDirty) {
            state.localDirty = true;
            state.save();
        }
    }

    synchronized void markLocalDirty() throws IOException {
        exitPublication = null;
        SyncState.markDirty();
        if (state.localDirty) return;
        state.localDirty = true;
        state.save();
    }

    synchronized boolean importIfNeeded() throws IOException {
        verifiedAtStartup = null;
        startupDecision = null;
        return importIfNeeded(true);
    }

    synchronized boolean validatePendingImport() throws IOException {
        return importIfNeeded(false);
    }

    boolean hasReceivedCampaign() {
        return verifiedAtStartup != null || state.lastRemoteSequence > 0;
    }

    boolean hasPublishedCampaign() {
        return !state.latestExportGeneration.isEmpty();
    }

    private boolean importIfNeeded(boolean apply) throws IOException {
        if (!Core.settings.getBool("mas-enable-import")) return false;
        SyncStore sync = syncStore(false);
        if (sync == null) return false;
        SyncStore backup = backupStore();
        if (!state.pendingDecision.isEmpty()) {
            if (apply && Vars.clientLoaded) throw new IOException("Full restart required for conflict resolution.");
            return finishDecision(sync, backup, apply);
        }
        reconcileOwnPublication(sync);

        CommittedSlot remote = latestCommitted(sync, remoteRole, "incoming.zip");
        if (remote == null) return false;
        SyncManifest manifest = remote.slot.manifest;

        if (manifest.generationId.equals(state.appliedGeneration)) {
            if (!state.lastRemoteGeneration.isEmpty() && (!state.lastRemoteGeneration.equals(manifest.generationId)
                    || !state.lastRemoteProducerId.equals(manifest.producerId)
                    || state.lastRemoteSequence != manifest.producerSequence
                    || !state.lastRemoteBase.equals(manifest.baseGenerationId)
                    || state.lastRemotePayloadSize != manifest.payloadSize
                    || !state.lastRemoteSha256.equals(manifest.sha256))) {
                throw new IOException("Sync conflict: an applied generation changed identity or history.");
            }
            rememberRemote(manifest);
            if (apply && !Vars.clientLoaded) verifiedAtStartup = manifest;
            if (apply && manifest.decision.startsWith("accept-")) {
                acknowledge(sync, manifest);
                if (state.latestExportGeneration.isEmpty()) describeReceipt(sync, manifest, role);
            } else if (apply && manifest.decision.startsWith("offer-") && !state.latestExportGeneration.isEmpty()) {
                ManifestSlot own = latestManifest(sync, role);
                if (own != null && own.manifest.generationId.equals(state.latestExportGeneration)
                        && own.manifest.baseGenerationId.equals(manifest.generationId)
                        && own.manifest.decision.equals(manifest.decision.replace("offer-", "accept-")))
                    describeReceipt(sync, own.manifest, remoteRole);
            }
            return false;
        }
        if (manifest.producerId.equals(state.deviceId)) throw new IOException("Sync conflict: the remote revision was produced by this device.");
        if (!state.lastRemoteProducerId.isEmpty() && !state.lastRemoteProducerId.equals(manifest.producerId)) {
            throw new IOException("Sync conflict: the remote device identity changed.");
        }
        if (state.lastRemoteProducerId.equals(manifest.producerId) && manifest.producerSequence <= state.lastRemoteSequence) {
            if (manifest.producerSequence == state.lastRemoteSequence && !manifest.generationId.equals(state.appliedGeneration)) {
                throw new IOException("Sync conflict: a remote sequence identifies two different revisions.");
            }
            return false;
        }

        if (apply && !Vars.clientLoaded) verifiedAtStartup = manifest;
        String expectedBase = state.expectedRemoteBase();
        boolean supersession = isSafeSupersession(state, manifest);
        ManifestSlot own = state.latestExportGeneration.isEmpty() ? null : latestManifest(sync, role);
        boolean ownOffer = own != null && own.manifest.decision.startsWith("offer-");
        boolean peerOffer = manifest.decision.startsWith("offer-");
        if (peerOffer && !state.localDirty && own != null
                && own.manifest.generationId.equals(manifest.otherParent) && own.manifest.sha256.equals(manifest.peerHash)
                && (!ownOffer || own.manifest.decision.equals(manifest.decision))
                && canAcceptOffer(sync, own)) {
            if (!apply) return true;
            if (Vars.clientLoaded) throw new IOException("Full restart required for conflict resolution.");
            Review current = new Review(new Divergence(manifest, remote.payload), state.expectedRemoteBase());
            if (!current.remote.fingerprint.equals(manifest.localProgress)) throw new IOException("Offer checksum mismatch.");
            createBackup(backup, manifest);
            stage(current, manifest.decision.replace("offer-", "accept-"), backup, workDirectory().child("review-own.zip"));
            return finishDecision(sync, backup, true);
        }
        boolean matchingAcceptance = ownOffer && manifest.decision.equals(own.manifest.decision.replace("offer-", "accept-"))
                && manifest.baseGenerationId.equals(own.manifest.generationId) && manifest.peerHash.equals(own.manifest.sha256)
                && manifest.sha256.equals(own.manifest.decision.equals("offer-" + role) ? own.manifest.sha256 : own.manifest.peerHash)
                && !state.selectedProgress.isEmpty();
        if (ownOffer && own.manifest.otherParent.equals(manifest.generationId)
                && own.manifest.peerHash.equals(manifest.sha256)) {
            if (apply) describeDecision(own.manifest, "offer");
            throw new IOException("Awaiting peer decision.");
        }
        boolean existingCampaign = state.producerSequence == 0 && SyncManifest.genesis.equals(state.appliedGeneration)
                && CampaignReview.local().hasInitialProgress();
        if ((localProgressChanged() && !matchingAcceptance) || existingCampaign || peerOffer
                || ((ownOffer || manifest.decision.startsWith("accept-")) && !matchingAcceptance)
                || (!expectedBase.equals(manifest.baseGenerationId) && !supersession)) {
            throw new Divergence(manifest, remote.payload);
        }

        Fi incoming = remote.payload;
        if (!apply) return true;
        try {
            createBackup(backup, manifest);
        } catch (IOException failure) {
            throw new IOException("Backup failed before import. Local data was not changed.", failure);
        }
        SyncState previousState = state.copy();
        SyncState targetState = state.copy();
        targetState.appliedGeneration = manifest.generationId;
        targetState.latestExportGeneration = "";
        targetState.latestExportBase = "";
        targetState.lastRemoteProducerId = manifest.producerId;
        targetState.lastRemoteBase = manifest.baseGenerationId;
        targetState.lastRemoteSequence = manifest.producerSequence;
        targetState.lastRemoteGeneration = manifest.generationId;
        targetState.lastRemotePayloadSize = manifest.payloadSize;
        targetState.lastRemoteSha256 = manifest.sha256;
        targetState.localDirty = false;
        targetState.syncedProgress = CampaignReview.archived(incoming).fingerprint;
        targetState.selectedProgress = "";
        requireCurrentPublication(sync, remote.slot);
        if (matchingAcceptance) {
            // The selected snapshot was already installed offline. Keep everything played since then.
            targetState.localDirty = state.localDirty || !state.selectedProgress.equals(CampaignReview.local().fingerprint);
            targetState.save();
            state = targetState;
            acknowledge(sync, manifest);
            incoming.delete();
            describeReceipt(sync, manifest, role);
            return true;
        }
        try {
            transaction.apply(incoming, previousState, targetState);
        } catch (IOException failure) {
            preserveFailedImport(backup, incoming, manifest);
            throw failure;
        }

        state = targetState;
        incoming.delete();
        return true;
    }

    String exportIfEnabled() throws IOException {
        return exportIfEnabled(null);
    }

    synchronized String exportIfEnabled(LocalSectorSave sector) throws IOException {
        exitPublication = null;
        if (!Core.settings.getBool("mas-enable-export")) return null;
        if (!state.pendingDecision.isEmpty()) return null;
        if (state.producerSequence == 0 && SyncManifest.genesis.equals(state.appliedGeneration)
                && !CampaignReview.local().hasInitialProgress()) return null;
        SyncStore sync = syncStore(true);
        reconcileOwnPublication(sync);
        ManifestSlot own = state.latestExportGeneration.isEmpty() ? null : latestManifest(sync, role);
        if (own != null && own.manifest.decision.startsWith("offer-")) return null;
        if (own != null && own.manifest.decision.startsWith("accept-")) {
            String receipt = remoteRole + "/received.txt";
            if (!sync.exists(receipt) || !own.manifest.generationId.equals(sync.readString(receipt))) return null;
        }
        ensureNoRemoteChange(sync);
        if (!state.syncedProgress.isEmpty() && !localProgressChanged()) {
            if (sector == null || own == null) return null;
            Fi committed = copyAndValidatePayload(sync, own, "confirmed.zip");
            try {
                sector.verify(CampaignReview.archived(committed));
                exitPublication = new DeliveryPublication(own.manifest, sync, Core.settings.getString("mas-sync-child", ""));
                return own.manifest.generationId;
            } finally {
                committed.delete();
            }
        }

        Fi archive = workDirectory().child("export.zip");
        archive.delete();
        try {
            archives.createArchive(archive);
            archives.validateArchive(archive);
            CampaignReview snapshot = CampaignReview.archived(archive);
            if (sector != null) sector.verify(snapshot);
            Hashing.Result localHash;
            try (InputStream input = archive.read()) {
                localHash = Hashing.digest(input);
            }

            String slot = "b".equals(state.nextSlot) ? "b" : "a";
            String payloadName = "slot-" + slot + ".zip";
            String payloadPath = role + "/" + payloadName;
            publishFile(sync, payloadPath, archive, "application/zip", localHash);

            SyncManifest manifest = new SyncManifest();
            manifest.producerRole = role;
            manifest.producerId = state.deviceId;
            manifest.producerSequence = state.producerSequence + 1;
            manifest.generationId = UUID.randomUUID().toString();
            manifest.baseGenerationId = state.appliedGeneration;
            manifest.payloadName = payloadName;
            manifest.payloadSize = localHash.size;
            manifest.sha256 = localHash.sha256;
            manifest.mindustryBuild = MindustryAutomaticSync.gameVersion();
            manifest.modVersion = modVersion;
            manifest.createdAt = System.currentTimeMillis();

            writeManifest(sync, role + "/slot-" + slot + ".json", manifest);

            SyncState published = state.copy();
            recordPublication(published, manifest, slot);
            published.localDirty = false;
            published.syncedProgress = snapshot.fingerprint;
            published.save();
            state = published;
            SyncState.clearDirty();
            if (sector != null) exitPublication = new DeliveryPublication(manifest, sync, Core.settings.getString("mas-sync-child", ""));
            return manifest.generationId;
        } finally {
            archive.delete();
        }
    }

    synchronized boolean stillPublished(DeliveryPublication expected) throws IOException {
        if (expected == null || exitPublication != expected || !state.latestExportGeneration.equals(expected.manifest.generationId)) return false;
        ManifestSlot latest = latestManifest(expected.store, role);
        return latest != null && equivalentRevision(expected.manifest, latest.manifest);
    }

    static final class Confirmation {
        final SyncManifest publication;
        final String devicePair;

        Confirmation(SyncManifest publication, String devicePair) {
            this.publication = publication;
            this.devicePair = devicePair;
        }
    }

    synchronized Confirmation checkDelivery(DeliveryConnection connection, String self) throws IOException {
        SyncStore sync = syncStore(false);
        if (sync == null) return null;
        if (verifiedAtStartup != null && Core.settings.getBool("mas-enable-export")) {
            ManifestSlot remote = latestManifest(sync, remoteRole);
            if (remote != null && equivalentRevision(remote.manifest, verifiedAtStartup)) {
                String path = role + "/delivery-" + receiptId(connection.folder, connection.receiver, self) + ".txt";
                String receipt = receiptFor(verifiedAtStartup);
                if (!sync.exists(path) || !receipt.equals(sync.readString(path))) sync.writeString(path, receipt);
            }
        }
        if (!hasPublishedCampaign()) return null;
        ManifestSlot own = latestManifest(sync, role);
        if (own == null || !own.manifest.producerId.equals(state.deviceId)
                || own.manifest.producerSequence != state.producerSequence
                || !own.manifest.generationId.equals(state.latestExportGeneration)) return null;
        String pair = receiptId(connection.folder, self, connection.receiver);
        String path = remoteRole + "/delivery-" + pair + ".txt";
        if (!sync.exists(path) || !receiptFor(own.manifest).equals(sync.readString(path))) return null;
        requireCurrentPublication(sync, own);
        return new Confirmation(own.manifest, pair);
    }

    private static String receiptFor(SyncManifest manifest) {
        return manifest.producerId + "\n" + manifest.producerSequence + "\n" + manifest.generationId
                + "\n" + manifest.payloadSize + "\n" + manifest.sha256;
    }

    private static String receiptId(String folder, String sender, String receiver) {
        String pair = folder + "\n" + sender + "\n" + receiver;
        return Hashing.hex(Hashing.sha256().digest(pair.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    static final class Divergence extends IOException {
        final SyncManifest peer;
        final Fi payload;

        Divergence(SyncManifest peer, Fi payload) {
            super("Campaign branches need review.");
            this.peer = peer;
            this.payload = payload;
        }
    }

    private boolean canAcceptOffer(SyncStore sync, ManifestSlot own) throws IOException {
        String advertised = CampaignReview.archived(copyAndValidatePayload(sync, own, "review-own.zip")).fingerprint;
        String current = CampaignReview.local().fingerprint;
        return advertised.equals(current) || (own.manifest.decision.startsWith("offer-") && state.selectedProgress.equals(current));
    }

    private boolean localProgressChanged() throws IOException {
        return state.localDirty || (!state.syncedProgress.isEmpty() && !state.syncedProgress.equals(CampaignReview.local().fingerprint));
    }

    static final class Review {
        final SyncManifest peer;
        final CampaignReview local;
        final CampaignReview remote;
        final String head;

        Review(Divergence conflict, String head) throws IOException {
            peer = conflict.peer;
            local = CampaignReview.local();
            remote = CampaignReview.archived(conflict.payload);
            this.head = head;
        }
    }

    synchronized Review review() throws IOException {
        try {
            validatePendingImport();
        } catch (Divergence conflict) {
            return new Review(conflict, state.expectedRemoteBase());
        }
        throw new IOException("Review expired.");
    }

    synchronized void confirm(Review shown, String choice) throws IOException {
        if (!("pc".equals(choice) || "android".equals(choice))) throw new IOException("Invalid campaign choice.");
        Review current = review();
        if (!equivalentRevision(shown.peer, current.peer) || !shown.head.equals(current.head)
                || !shown.local.fingerprint.equals(current.local.fingerprint)) throw new IOException("Review expired.");

        stage(current, "offer-" + choice, backupStore(), null);
    }

    private void stage(Review current, String decision, SyncStore backup, Fi reviewedLocal) throws IOException {
        SyncManifest record = new SyncManifest();
        record.protocolVersion = 2;
        record.modVersion = modVersion;
        record.mindustryBuild = MindustryAutomaticSync.gameVersion();
        record.producerId = state.deviceId;
        record.producerRole = role;
        record.producerSequence = state.producerSequence + 1;
        record.payloadName = "slot-" + state.nextSlot + ".zip";
        record.decision = decision;
        record.localProgress = current.local.fingerprint;
        record.peerHash = current.peer.sha256;
        record.baseGenerationId = decision.startsWith("offer-") ? state.appliedGeneration : current.peer.generationId;
        record.otherParent = current.peer.generationId;
        record.localParent = current.head;

        Fi local = reviewedLocal == null ? workDirectory().child("decision-local.zip") : reviewedLocal;
        if (reviewedLocal == null) archives.createArchive(local);
        archives.validateArchive(local);
        Hashing.Result localHash;
        try (InputStream input = local.read()) { localHash = Hashing.digest(input); }
        Hashing.Result peerHash = new Hashing.Result(current.peer.payloadSize, current.peer.sha256);
        boolean usePeer = decision.equals("accept-" + remoteRole);
        Hashing.Result selected = usePeer ? peerHash : localHash;
        record.localArchiveHash = localHash.sha256;
        record.payloadSize = selected.size;
        record.sha256 = selected.sha256;
        record.generationId = record.decisionId();
        String prefix = archivePrefix(record);
        try {
            publishFile(backup, prefix + role + ".zip", local, "application/zip", localHash);
            publishFile(backup, prefix + remoteRole + ".zip", workDirectory().child("incoming.zip"), "application/zip", peerHash);
            writeManifest(backup, prefix + "record.json", record);
            retainDecisions(backup, prefix);
        } catch (IOException | RuntimeException failure) {
            throw new IOException("Backup failed before staging the campaign choice.", failure);
        }

        SyncState staged = state.copy();
        staged.pendingDecision = record.toJson();
        staged.reviewedPeer = current.peer.toJson();
        staged.save();
        state = staged;
        local.delete();
    }

    private static String archivePrefix(SyncManifest record) {
        return "Conflicts/" + String.format(java.util.Locale.ROOT, "%019d-", record.producerSequence)
                + record.generationId + "-";
    }

    private void retainDecisions(SyncStore backup, String current) throws IOException {
        java.util.TreeSet<String> groups = new java.util.TreeSet<>();
        Seq<String> listed = backup.list("Conflicts");
        for (String name : listed) {
            if (name.matches("[0-9]{19}-[0-9a-f-]{36}-(pc\\.zip|android\\.zip|record\\.json)"))
                groups.add("Conflicts/" + name.substring(0, 57));
        }
        groups.remove(current);
        while (groups.size() >= 5) {
            String prefix = groups.first();
            for (String candidate : groups) {
                if (!listed.contains(candidate.substring("Conflicts/".length()) + "record.json")) { prefix = candidate; break; }
            }
            for (String suffix : new String[]{"pc.zip", "android.zip", "record.json"})
                if (backup.exists(prefix + suffix)) backup.delete(prefix + suffix);
            groups.remove(prefix);
        }
    }

    boolean canReconsider() {
        return !state.pendingDecision.isEmpty() && !state.decisionApplied
                && !Core.settings.getDataDirectory().child("mas-transaction").exists();
    }

    synchronized void reconsider() throws IOException {
        if (!canReconsider()) throw new IOException("Full restart required for conflict resolution.");
        SyncState previous = state.copy();
        clearDecision(previous);
        previous.save();
        state = previous;
    }

    private boolean finishDecision(SyncStore sync, SyncStore backup, boolean apply) throws IOException {
        SyncManifest record = SyncManifest.fromJson(state.pendingDecision);
        String slot = state.nextSlot;
        record.validate(role, "slot-" + slot + ".zip");
        ManifestSlot own = latestManifest(sync, role);
        if (own != null && state.decisionApplied && equivalentRevision(record, own.manifest)) {
            copyAndValidatePayload(sync, own, "decision-published.zip");
            if (apply) finishPublication(sync, record, slot);
            return true;
        }
        if (own != null && (!own.manifest.producerId.equals(state.deviceId)
                || own.manifest.producerSequence != state.producerSequence))
            throw new IOException("Sync conflict: unexpected writer during resolution.");
        CommittedSlot remote = latestCommitted(sync, remoteRole, "decision-peer.zip");
        if (remote == null || !equivalentRevision(SyncManifest.fromJson(state.reviewedPeer), remote.slot.manifest)
                || (!state.decisionApplied && !record.localProgress.equals(CampaignReview.local().fingerprint))) {
            if (!apply) throw new IOException("Review expired.");
            SyncState stale = state.copy();
            stale.localDirty = true;
            clearDecision(stale);
            stale.save();
            state = stale;
            throw new IOException("Review expired.");
        }

        boolean publishPeer = record.decision.equals("accept-" + remoteRole);
        String prefix = archivePrefix(record);
        String selectedPath = prefix + (publishPeer ? remoteRole : role) + ".zip";
        String otherPath = prefix + (publishPeer ? role : remoteRole) + ".zip";
        String otherHash = publishPeer ? record.localArchiveHash : record.peerHash;
        if (!backup.exists(selectedPath) || !backup.exists(otherPath)) throw new IOException("Decision backup unavailable.");
        try (InputStream input = backup.read(otherPath)) {
            if (!Hashing.copy(input, null, SyncManifest.maxPayloadSize).sha256.equals(otherHash))
                throw new IOException("Decision backup checksum mismatch.");
        }
        Fi selected = workDirectory().child("decision-selected.zip");
        try (InputStream in = backup.read(selectedPath); OutputStream out = selected.write(false)) {
            Hashing.Result hash = Hashing.copy(in, out, SyncManifest.maxPayloadSize);
            if (hash.size != record.payloadSize || !hash.sha256.equals(record.sha256))
                throw new IOException("Decision backup checksum mismatch.");
        }
        archives.validateArchive(selected);
        if (!apply) return true;
        if (!state.decisionApplied) {
            SyncState target = state.copy();
            target.decisionApplied = true;
            target.localDirty = false;
            target.syncedProgress = record.decision.endsWith("-" + role) ? record.localProgress
                    : CampaignReview.archived(remote.payload).fingerprint;
            if (record.decision.startsWith("accept-")) {
                target.selectedProgress = "";
                target.appliedGeneration = remote.slot.manifest.generationId;
                target.latestExportBase = target.latestExportGeneration = "";
                setRemote(target, remote.slot.manifest);
            } else {
                target.selectedProgress = target.syncedProgress;
            }
            if (record.decision.endsWith("-" + remoteRole)) transaction.apply(remote.payload, state, target);
            else {
                target.save();
                SyncState.clearDirty();
            }
            state = target;
        }
        if (!Core.settings.getBool("mas-enable-export")) {
            describeDecision(record, record.decision.startsWith("offer-") ? "queued-offer" : "queued-accept");
            return true;
        }
        publishFile(sync, role + "/" + record.payloadName, selected, "application/zip",
                new Hashing.Result(record.payloadSize, record.sha256));
        writeManifest(sync, role + "/slot-" + slot + ".json", record);
        finishPublication(sync, record, slot);
        return true;
    }

    private void finishPublication(SyncStore sync, SyncManifest record, String slot) throws IOException {
        SyncState target = state.copy();
        recordPublication(target, record, slot);
        clearDecision(target);
        target.save();
        state = target;
        if (record.decision.startsWith("offer-")) describeDecision(record, "offer");
        else describeReceipt(sync, record, remoteRole);
    }

    private void describeReceipt(SyncStore sync, SyncManifest accepted, String writer) {
        String path = writer + "/received.txt";
        boolean confirmed = false;
        try {
            confirmed = sync.exists(path) && accepted.generationId.equals(sync.readString(path));
        } catch (IOException | SecurityException unavailable) { /* Show only what this device can verify. */ }
        describeDecision(accepted, confirmed ? "done" : writer.equals(role) ? "send-receipt" : "accept");
    }

    private void acknowledge(SyncStore sync, SyncManifest accepted) throws IOException {
        if (!Core.settings.getBool("mas-enable-export")) return;
        String path = role + "/received.txt";
        if (!sync.exists(path) || !accepted.generationId.equals(sync.readString(path))) {
            sync.writeString(path, accepted.generationId);
            if (!accepted.generationId.equals(sync.readString(path))) throw new IOException("Incomplete decision receipt.");
        }
    }

    private static void clearDecision(SyncState target) {
        target.pendingDecision = target.reviewedPeer = "";
        target.decisionApplied = false;
    }

    private static void recordPublication(SyncState target, SyncManifest record, String slot) {
        target.producerSequence = record.producerSequence;
        target.latestExportGeneration = record.generationId;
        target.latestExportBase = record.baseGenerationId;
        target.nextSlot = "a".equals(slot) ? "b" : "a";
    }

    private void writeManifest(SyncStore store, String path, SyncManifest manifest) throws IOException {
        store.writeString(path, manifest.toJson());
        SyncManifest written = SyncManifest.fromJson(store.readString(path));
        written.validate(role, manifest.payloadName);
        if (!equivalentRevision(manifest, written)) throw new IOException("Published manifest verification failed.");
    }

    private SyncStore syncStore(boolean initialize) throws IOException {
        if (Core.settings.getDataDirectory().child("mas-transaction").exists()) throw new IOException("Full restart required for import recovery.");
        String location = Core.settings.getString("mas-sync-location").trim();
        if (location.isEmpty()) throw new IOException("The Auto Sync folder has not been selected.");
        SyncStore store = sharedFolder(location, Core.settings.getString("mas-sync-child", ""));
        ensureNoSyncthingConflicts(store);
        String marker = existingMarker(store);
        if (marker == null && state.syncRootId.isEmpty()) {
            if (hasSlotData(store)) throw new IOException("Sync root marker missing.");
            if (!initialize) return null;
        }
        bindSyncRoot(store, marker);
        return store;
    }

    private SyncStore sharedFolder(String location, String child) throws IOException {
        validateAgainstDataDirectory(location, "Auto Sync");
        if (Vars.android && AndroidTreeSyncStore.isStorageRoot(location)) throw new IOException("Select a folder inside storage, not the storage root.");
        SyncStore parent = stores.open(location);
        return child.isEmpty() ? parent : new SharedSubfolder(parent, child);
    }

    synchronized void connect(String location) throws IOException {
        SyncStore parent = sharedFolder(location, "");
        if (!Vars.android && !(new File(location).isDirectory() && new File(location).canWrite()))
            throw new IOException("Shared folder permission denied.");
        String child = null;
        for (String candidate : new String[]{"", "MinSync", "AutoSync"}) {
            SyncStore folder = candidate.isEmpty() ? parent : new SharedSubfolder(parent, candidate);
            if (existingMarker(folder) == null && !hasSlotData(folder)) continue;
            if (child != null) throw new IOException("Multiple sync folders. Select the original folder directly.");
            child = candidate;
        }
        if (child == null) child = "MinSync";
        SyncStore selected = sharedFolder(location, child);
        ensureNoSyncthingConflicts(selected);
        String marker = existingMarker(selected);
        if (marker != null) {
            String id = selected.readString(marker).trim();
            try { UUID.fromString(id); } catch (IllegalArgumentException e) { throw new IOException("Invalid folder identity.", e); }
            if (!state.syncRootId.isEmpty() && !state.syncRootId.equals(id)) throw new IOException("Different sync folder identity.");
        } else if (!state.syncRootId.isEmpty() || hasSlotData(selected)) {
            throw new IOException("Original folder identity missing.");
        }
        backupStore(stores, Core.settings.getString("mas-backup-location", ""), location);
        boolean first = Core.settings.getString("mas-sync-location", "").isEmpty();
        if (first && !state.pendingDecision.isEmpty()) {
            // Native Import Data restores unlinked settings but keeps this device's sync history.
            ManifestSlot own = latestManifest(selected, role);
            if (own == null || !equivalentRevision(SyncManifest.fromJson(state.pendingDecision), own.manifest)) {
                SyncState restored = state.copy();
                clearDecision(restored);
                restored.selectedProgress = "";
                restored.localDirty = true;
                restored.save();
                state = restored;
            }
        }
        Core.settings.put("mas-sync-location", location);
        Core.settings.put("mas-sync-child", child);
        if (first) {
            Core.settings.put("mas-enable-import", true);
            Core.settings.put("mas-enable-export", true);
        }
        Core.settings.forceSave();
    }

    private String existingMarker(SyncStore store) throws IOException {
        // Legacy roots use one shared marker. New peers can initialize offline without writing the same file.
        for (String marker : new String[]{rootMarker, "mas-root-" + role + ".txt", "mas-root-" + remoteRole + ".txt"}) {
            if (store.exists(marker)) return marker;
        }
        return null;
    }

    private boolean hasSlotData(SyncStore store) throws IOException {
        for (String writer : new String[]{"pc", "android"}) {
            for (String name : store.list(writer)) {
                if (name.startsWith("slot-a.") || name.startsWith("slot-b.") || name.equals("received.txt")) return true;
            }
        }
        return false;
    }

    private void bindSyncRoot(SyncStore store, String marker) throws IOException {
        String rootId;
        if (marker != null) {
            rootId = store.readString(marker).trim();
            try {
                UUID.fromString(rootId);
            } catch (RuntimeException e) {
                throw new IOException("The Auto Sync folder identity is invalid.", e);
            }
        } else {
            if (!state.syncRootId.isEmpty()) throw new IOException("The Auto Sync folder identity is missing. Restore the original folder.");
            rootId = UUID.randomUUID().toString();
            String ownMarker = "mas-root-" + role + ".txt";
            store.writeString(ownMarker, rootId);
            if (!rootId.equals(store.readString(ownMarker).trim())) throw new IOException("Could not verify the Auto Sync folder identity.");
        }
        if (state.syncRootId.isEmpty()) {
            state.syncRootId = rootId;
            state.save();
        } else if (!state.syncRootId.equals(rootId)) {
            throw new IOException("The Auto Sync folder changed. Restore the original folder.");
        }
    }

    void chooseBackup(String location) throws IOException {
        if (!state.pendingDecision.isEmpty() && !location.equals(Core.settings.getString("mas-backup-location", "")))
            throw new IOException("Backup in use by pending decision.");
        if (!Vars.android && !location.isEmpty() && !(new File(location).isDirectory() && new File(location).canWrite()))
            throw new IOException("Backup folder permission denied.");
        backupStore(stores, location, Core.settings.getString("mas-sync-location", ""));
        Core.settings.put("mas-backup-location", location);
        Core.settings.forceSave();
    }

    SyncStore backupStore() throws IOException {
        return configuredBackups(stores);
    }

    static SyncStore configuredBackups(SyncStores.Opener stores) throws IOException {
        return backupStore(stores, Core.settings.getString("mas-backup-location", "").trim(),
                Core.settings.getString("mas-sync-location", "").trim());
    }

    private static SyncStore backupStore(SyncStores.Opener stores, String location, String syncLocation) throws IOException {
        if (location.isEmpty()) {
            File parent = Vars.android ? AndroidTreeSyncStore.privateDirectory() : Core.settings.getDataDirectory().file();
            File directory = new File(parent.getCanonicalFile(), "minsync-backups");
            if (!directory.equals(directory.getCanonicalFile())) throw new IOException("Unsafe automatic backup folder.");
            return new DesktopSyncStore(directory.getPath());
        }
        if (Vars.android) {
            if (AndroidTreeSyncStore.isStorageRoot(location)) throw new IOException("Select a backup folder inside storage, not the storage root.");
            if (!syncLocation.isEmpty() && AndroidTreeSyncStore.overlaps(location, syncLocation)) {
                throw new IOException("Sync and backup folders must not overlap.");
            }
        } else {
            validateAgainstDataDirectory(location, "backup");
            File backup = new File(location).getCanonicalFile();
            for (File parent = backup; parent != null; parent = parent.getParentFile()) {
                if (new File(parent, ".stfolder").exists()) throw new IOException("Backup folder is shared by Syncthing.");
            }
            if (!syncLocation.isEmpty() && overlaps(backup, new File(syncLocation).getCanonicalFile()))
                throw new IOException("Sync and backup folders must not overlap.");
        }
        SyncStore store = stores.open(location);
        if (Vars.android && store.exists(".stfolder")) throw new IOException("Backup folder is shared by Syncthing.");
        return store;
    }

    private Fi workDirectory() {
        Fi work = Core.settings.getDataDirectory().child("mas-work");
        work.mkdirs();
        return work;
    }

    private List<ManifestSlot> manifestCandidates(SyncStore store, String producerRole) throws IOException {
        List<ManifestSlot> valid = new ArrayList<>();
        IOException problem = null;
        IOException compatibilityProblem = null;
        long newestIncompatible = -1;
        boolean found = false;
        for (String slot : new String[]{"a", "b"}) {
            String path = producerRole + "/slot-" + slot + ".json";
            if (!store.exists(path)) {
                if (!producerRole.equals(role) && store.exists(producerRole + "/slot-" + slot + ".zip"))
                    throw new IOException("Incomplete transfer: payload arrived before manifest.");
                continue;
            }
            found = true;
            SyncManifest manifest;
            try {
                manifest = SyncManifest.fromJson(store.readString(path));
                manifest.validateEnvelope(producerRole, "slot-" + slot + ".zip");
            } catch (RuntimeException | IOException e) {
                problem = new IOException("Invalid " + producerRole + " manifest in slot " + slot + ".", e);
                if (!producerRole.equals(role) || !slot.equals(state.nextSlot)) throw new IOException("Incomplete manifest.", e);
                if (state.decisionApplied && !state.pendingDecision.isEmpty()) { found = !valid.isEmpty(); continue; }
                Log.warn("MAS ignored invalid manifest @", path);
                continue;
            }
            try {
                manifest.validate(producerRole, "slot-" + slot + ".zip");
                if (!isSupportedModVersion(manifest.modVersion)) throw new IllegalArgumentException("Auto Sync version mismatch.");
                valid.add(new ManifestSlot(slot, manifest));
            } catch (RuntimeException e) {
                if (manifest.producerSequence >= newestIncompatible) {
                    newestIncompatible = manifest.producerSequence;
                    compatibilityProblem = new IOException("Incompatible " + producerRole + " revision in slot " + slot + ".", e);
                }
                Log.warn("MAS blocked incompatible manifest @", path);
            }
        }
        Collections.sort(valid, new Comparator<ManifestSlot>() {
            @Override
            public int compare(ManifestSlot left, ManifestSlot right) {
                return Long.compare(right.manifest.producerSequence, left.manifest.producerSequence);
            }
        });
        if (valid.size() > 1 && !valid.get(0).manifest.producerId.equals(valid.get(1).manifest.producerId)) {
            throw new IOException("Sync conflict: slots contain different producer identities.");
        }
        long newestValid = valid.isEmpty() ? -1 : valid.get(0).manifest.producerSequence;
        if (compatibilityProblem != null && newestIncompatible >= newestValid) throw compatibilityProblem;
        if (valid.isEmpty()) {
            if (found && problem != null) throw problem;
            return valid;
        }
        if (valid.size() > 1 && valid.get(0).manifest.producerSequence == valid.get(1).manifest.producerSequence) {
            SyncManifest first = valid.get(0).manifest;
            SyncManifest second = valid.get(1).manifest;
            if (!equivalentRevision(first, second)) {
                throw new IOException("Sync conflict: two different revisions use the same sequence.");
            }
        }
        return valid;
    }

    private ManifestSlot latestManifest(SyncStore store, String producerRole) throws IOException {
        List<ManifestSlot> candidates = manifestCandidates(store, producerRole);
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private CommittedSlot latestCommitted(SyncStore store, String producerRole, String localName) throws IOException {
        ManifestSlot newest = latestManifest(store, producerRole);
        if (newest == null) return null;
        Fi payload = copyAndValidatePayload(store, newest, localName);
        if (producerRole.equals(remoteRole)) requireCurrentPublication(store, newest);
        return new CommittedSlot(newest, payload);
    }

    private void requireCurrentPublication(SyncStore store, ManifestSlot captured) throws IOException {
        ManifestSlot current = latestManifest(store, captured.manifest.producerRole);
        if (current == null || !current.slot.equals(captured.slot) || !equivalentRevision(current.manifest, captured.manifest))
            throw new IOException("Incomplete transfer: publication changed during verification.");
    }

    private Fi copyAndValidatePayload(SyncStore store, ManifestSlot slot, String localName) throws IOException {
        SyncManifest manifest = slot.manifest;
        String payloadPath = manifest.producerRole + "/" + manifest.payloadName;
        if (!store.exists(payloadPath)) throw new IOException("Sync payload is missing: " + payloadPath);
        long storedSize = store.size(payloadPath);
        if (storedSize > SyncManifest.maxPayloadSize || (storedSize >= 0 && storedSize != manifest.payloadSize)) {
            throw new IOException("Sync payload is incomplete or has an unexpected size.");
        }

        Fi local = workDirectory().child(localName);
        local.delete();
        Hashing.Result result;
        try (InputStream input = store.read(payloadPath); OutputStream output = local.write(false, 8192)) {
            result = Hashing.copy(input, output, manifest.payloadSize);
        }
        if (result.size != manifest.payloadSize || !result.sha256.equals(manifest.sha256)) {
            local.delete();
            throw new IOException("Sync payload is incomplete or corrupted.");
        }
        archives.validateArchive(local);
        return local;
    }

    private void publishFile(SyncStore store, String path, Fi source, String mimeType, Hashing.Result expected) throws IOException {
        try (InputStream input = source.read(); OutputStream output = store.write(path, mimeType)) {
            Hashing.copy(input, output);
        }
        Hashing.Result published;
        try (InputStream input = store.read(path)) {
            published = Hashing.digest(input);
        }
        if (published.size != expected.size || !published.sha256.equals(expected.sha256)) {
            throw new IOException("Published payload verification failed.");
        }
    }

    private void createBackup(SyncStore backup, SyncManifest incoming) throws IOException {
        Fi local = workDirectory().child("backup.zip");
        local.delete();
        try {
            String owner = "{\"device\":\"" + state.deviceId + "\"}";
            discardInterruptedBackups(backup, owner);
            archives.createArchive(local);
            archives.validateArchive(local);
            Hashing.Result hash;
            try (InputStream input = local.read()) {
                hash = Hashing.digest(input);
            }
            long time = System.currentTimeMillis();
            String name;
            do {
                name = String.format(java.util.Locale.ROOT, "AutoSync/pre-import-%013d-%s.zip", time++, incoming.generationId);
            } while (backup.exists(name) || backup.exists(name + ".pending.json"));
            String pending = name + ".pending.json";
            try {
                backup.writeString(pending, owner);
                publishFile(backup, name, local, "application/zip", hash);
                backup.delete(pending);
            } catch (IOException | RuntimeException failure) {
                try {
                    backup.delete(name);
                    backup.delete(pending);
                } catch (IOException | RuntimeException cleanup) {
                    failure.addSuppressed(cleanup);
                }
                throw failure;
            }
            retainBackups(backup, name.substring("AutoSync/".length()));
        } finally {
            local.delete();
        }
    }

    private void retainBackups(SyncStore backup, String protectedName) throws IOException {
        Seq<String> listed = backup.list("AutoSync");
        List<String> names = new ArrayList<>();
        for (String name : listed) if (completedBackup(name, listed)) names.add(name);
        Collections.sort(names);
        while (names.size() > 10) {
            int index = names.get(0).equals(protectedName) ? 1 : 0;
            backup.delete("AutoSync/" + names.remove(index));
        }
    }

    static boolean completedBackup(String name, Seq<String> listed) {
        return name.matches("pre-import-[0-9]{13}-[0-9a-f-]{36}\\.zip") && !listed.contains(name + ".pending.json");
    }

    private static void discardInterruptedBackups(SyncStore backup, String owner) throws IOException {
        for (String marker : backup.list("AutoSync")) {
            if (!marker.matches("pre-import-[0-9]{13}-[0-9a-f-]{36}\\.zip\\.pending\\.json")) continue;
            String path = "AutoSync/" + marker;
            try (InputStream input = new java.io.BufferedInputStream(backup.read(path))) {
                int i = 0;
                while (i < owner.length() && input.read() == owner.charAt(i)) i++;
                if (i != owner.length() || input.read() != -1) continue;
            }
            backup.delete(path.substring(0, path.length() - ".pending.json".length()));
            backup.delete(path);
        }
    }

    private void preserveFailedImport(SyncStore backup, Fi incoming, SyncManifest manifest) {
        try {
            Hashing.Result hash;
            try (InputStream input = incoming.read()) {
                hash = Hashing.digest(input);
            }
            String name = "FailedImports/failed-" + System.currentTimeMillis() + "-" + manifest.generationId + ".zip";
            publishFile(backup, name, incoming, "application/zip", hash);
            retainFailedImports(backup);
        } catch (Throwable e) {
            Log.err("MAS could not preserve failed import.", e);
        }
    }

    private void retainFailedImports(SyncStore backup) throws IOException {
        List<String> names = new ArrayList<>();
        for (String name : backup.list("FailedImports")) {
            if (name.startsWith("failed-") && name.endsWith(".zip")) names.add(name);
        }
        Collections.sort(names);
        while (names.size() > 5) backup.delete("FailedImports/" + names.remove(0));
    }

    private void ensureNoRemoteChange(SyncStore sync) throws IOException {
        if (hasRemoteChange(sync)) throw new IOException("Peer pending; recheck the pending import.");
    }

    synchronized boolean campaignNeedsCheck() throws IOException {
        SyncStore sync = syncStore(false);
        if (sync == null) return false;
        if (!state.pendingDecision.isEmpty()) {
            if (!state.decisionApplied) return true;
            ManifestSlot peer = latestManifest(sync, remoteRole);
            return peer != null && !equivalentRevision(SyncManifest.fromJson(state.reviewedPeer), peer.manifest);
        }
        if (!state.selectedProgress.isEmpty()) {
            ManifestSlot own = latestManifest(sync, role);
            ManifestSlot peer = latestManifest(sync, remoteRole);
            if (own != null && peer != null && own.manifest.decision.startsWith("offer-")
                    && own.manifest.otherParent.equals(peer.manifest.generationId)
                    && own.manifest.peerHash.equals(peer.manifest.sha256)) return false;
        }
        return hasRemoteChange(sync);
    }

    private boolean hasRemoteChange(SyncStore sync) throws IOException {
        ManifestSlot remote = latestManifest(sync, remoteRole);
        if (remote == null) return false;
        SyncManifest manifest = remote.manifest;
        if (manifest.generationId.equals(state.appliedGeneration) && state.lastRemoteGeneration.isEmpty()) return false;
        if (state.lastRemoteProducerId.equals(manifest.producerId)) {
            if (manifest.producerSequence < state.lastRemoteSequence) return false;
            if (manifest.producerSequence == state.lastRemoteSequence) {
                if (manifest.generationId.equals(state.lastRemoteGeneration) && manifest.sha256.equals(state.lastRemoteSha256)
                        && manifest.payloadSize == state.lastRemotePayloadSize && manifest.baseGenerationId.equals(state.lastRemoteBase)) return false;
                throw new IOException("Sync conflict: the recorded peer revision changed.");
            }
        }
        return true;
    }

    private void reconcileOwnPublication(SyncStore sync) throws IOException {
        ManifestSlot latest = latestManifest(sync, role);
        if (latest == null) return;
        if (!state.deviceId.equals(latest.manifest.producerId)
                || (latest.manifest.producerSequence == state.producerSequence && !state.latestExportGeneration.isEmpty()
                && !state.latestExportGeneration.equals(latest.manifest.generationId)))
            throw new IOException("Sync conflict: unexpected local publication identity.");
        if (latest.manifest.producerSequence <= state.producerSequence) return;
        CommittedSlot own = latestCommitted(sync, role, "reconcile.zip");
        if (own == null || own.slot.manifest.producerSequence <= state.producerSequence) return;
        String publishedProgress = CampaignReview.archived(own.payload).fingerprint;
        boolean unchanged = publishedProgress.equals(CampaignReview.local().fingerprint);
        own.payload.delete();
        if (!state.deviceId.equals(own.slot.manifest.producerId)) {
            throw new IOException("Sync conflict: local publications use a different device identity.");
        }
        state.producerSequence = own.slot.manifest.producerSequence;
        state.appliedGeneration = own.slot.manifest.baseGenerationId;
        state.latestExportGeneration = own.slot.manifest.generationId;
        state.latestExportBase = own.slot.manifest.baseGenerationId;
        state.nextSlot = "a".equals(own.slot.slot) ? "b" : "a";
        state.localDirty = !unchanged;
        state.syncedProgress = publishedProgress;
        state.save();
        if (unchanged) SyncState.clearDirty();
        else SyncState.markDirty();
    }

    private void rememberRemote(SyncManifest manifest) throws IOException {
        if (manifest.generationId.equals(state.lastRemoteGeneration)) return;
        setRemote(state, manifest);
        state.save();
    }

    private static void setRemote(SyncState state, SyncManifest manifest) {
        state.lastRemoteProducerId = manifest.producerId;
        state.lastRemoteBase = manifest.baseGenerationId;
        state.lastRemoteSequence = manifest.producerSequence;
        state.lastRemoteGeneration = manifest.generationId;
        state.lastRemotePayloadSize = manifest.payloadSize;
        state.lastRemoteSha256 = manifest.sha256;
    }

    private static void validateAgainstDataDirectory(String location, String label) throws IOException {
        if (Vars.android) return;
        File selected = new File(location).getCanonicalFile();
        if (selected.getParentFile() == null) throw new IOException("The " + label + " folder cannot be a drive root.");
        File data = Core.settings.getDataDirectory().file().getCanonicalFile();
        if (overlaps(selected, data)) throw new IOException("The " + label + " folder must be outside Mindustry data.");
    }

    private static boolean overlaps(File first, File second) {
        String a = first.getPath();
        String b = second.getPath();
        return a.equalsIgnoreCase(b)
                || a.regionMatches(true, 0, b + File.separator, 0, b.length() + 1)
                || b.regionMatches(true, 0, a + File.separator, 0, a.length() + 1);
    }

    private void ensureNoSyncthingConflicts(SyncStore store) throws IOException {
        for (String directory : new String[]{"", "pc", "android"}) {
            for (String name : store.list(directory)) {
                if (name.toLowerCase(java.util.Locale.ROOT).contains("sync-conflict")) {
                    throw new IOException("Syncthing conflict detected. Resolve the conflicting files before syncing.");
                }
            }
        }
    }

    static boolean isSafeSupersession(SyncState state, SyncManifest manifest) {
        return state.latestExportGeneration.isEmpty()
                && !state.localDirty
                && state.lastRemoteProducerId.equals(manifest.producerId)
                && manifest.producerSequence > state.lastRemoteSequence
                && manifest.baseGenerationId.equals(state.lastRemoteBase);
    }

    static boolean isSupportedModVersion(String version) {
        return supportsDecisionRecords(version) || "0.3.0-beta.1".equals(version) || "0.2.0".equals(version);
    }

    static boolean supportsDecisionRecords(String version) {
        return modVersion.equals(version) || "0.3.0-beta.4".equals(version)
                || "0.3.0-beta.3".equals(version) || "0.3.0-beta.2".equals(version);
    }

    static boolean equivalentRevision(SyncManifest first, SyncManifest second) {
        return first.producerRole.equals(second.producerRole)
                && first.producerSequence == second.producerSequence
                && first.generationId.equals(second.generationId)
                && first.producerId.equals(second.producerId)
                && first.baseGenerationId.equals(second.baseGenerationId)
                && first.payloadName.equals(second.payloadName)
                && first.payloadSize == second.payloadSize
                && first.sha256.equals(second.sha256)
                && first.mindustryBuild.equals(second.mindustryBuild)
                && first.modVersion.equals(second.modVersion)
                && first.protocolVersion == second.protocolVersion
                && first.scopeVersion == second.scopeVersion
                && first.decision.equals(second.decision) && first.otherParent.equals(second.otherParent)
                && first.localParent.equals(second.localParent)
                && first.peerHash.equals(second.peerHash) && first.localProgress.equals(second.localProgress)
                && first.localArchiveHash.equals(second.localArchiveHash)
                && first.createdAt == second.createdAt;
    }

    private static final class ManifestSlot {
        final String slot;
        final SyncManifest manifest;

        ManifestSlot(String slot, SyncManifest manifest) {
            this.slot = slot;
            this.manifest = manifest;
        }
    }

    private static final class CommittedSlot {
        final ManifestSlot slot;
        final Fi payload;

        CommittedSlot(ManifestSlot slot, Fi payload) {
            this.slot = slot;
            this.payload = payload;
        }
    }
}

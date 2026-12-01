package mas;

import arc.Core;
import arc.files.Fi;
import arc.struct.Seq;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class ImportTransaction {
    private static final String prepared = "PREPARED";
    private static final String applying = "APPLYING";
    private static final String dataApplied = "DATA_APPLIED";
    private static final String committed = "COMMITTED";
    private static final String rolledBack = "ROLLED_BACK";

    private final ExportManager archives;
    private final Fi dataDirectory;
    private final Fi transactionDirectory;
    private final Fi incomingDirectory;
    private final Fi previousArchive;
    private final Fi restoreDirectory;
    private final Fi journal;
    private final Fi previousStateFile;
    private final Fi targetStateFile;

    ImportTransaction(ExportManager archives) {
        this.archives = archives;
        dataDirectory = Core.settings.getDataDirectory();
        transactionDirectory = dataDirectory.child("mas-transaction");
        incomingDirectory = transactionDirectory.child("incoming");
        previousArchive = transactionDirectory.child("previous.zip");
        restoreDirectory = transactionDirectory.child("restore");
        journal = transactionDirectory.child("journal.txt");
        previousStateFile = transactionDirectory.child("previous-state.json");
        targetStateFile = transactionDirectory.child("target-state.json");
    }

    void recoverIfRequired() throws IOException {
        if (!transactionDirectory.exists()) return;
        if (mindustry.Vars.clientLoaded) throw new IOException("Full restart required for import recovery.");
        String phase = journal.exists() ? journal.readString().trim() : prepared;
        for (String marker : new String[]{applying, dataApplied, "ROLLING_BACK", committed, rolledBack}) {
            if (transactionDirectory.child(marker).exists()) phase = marker;
        }
        if (committed.equals(phase) || rolledBack.equals(phase)) {
            finish();
            return;
        }
        if (prepared.equals(phase)) {
            finish();
            return;
        }
        if (dataApplied.equals(phase)) {
            try {
                persist(SyncState.fromJson(targetStateFile.readString()));
                phase(committed);
            } catch (Throwable failure) {
                phase("ROLLING_BACK");
                restorePrevious();
                restorePreviousState();
                Core.settings.clear();
                Core.settings.load();
                phase(rolledBack);
                finish();
                throw new IOException("Could not finish the interrupted import; previous data was restored.", failure);
            }
            finish();
            return;
        }
        if (!applying.equals(phase) && !"ROLLING_BACK".equals(phase)) throw new IOException("Unknown import recovery phase. Transaction evidence was preserved.");
        restorePrevious();
        restorePreviousState();
        Core.settings.clear();
        Core.settings.load();
        phase(rolledBack);
        finish();
    }

    void apply(Fi archive, SyncState previousState, SyncState targetState) throws IOException {
        if (mindustry.Vars.clientLoaded) throw new IOException("Full restart required for import.");
        if (transactionDirectory.exists()) throw new IOException("An unfinished import transaction exists.");
        incomingDirectory.mkdirs();
        try {
            archives.extractArchive(archive, incomingDirectory);
            archives.validateArchive(archive);
            archives.validateManagedTree(incomingDirectory);
            archives.createArchive(dataDirectory, previousArchive);
            archives.validateArchive(previousArchive);
            writeDurable(previousStateFile, previousState.toJson());
            writeDurable(targetStateFile, targetState.toJson());
            SyncState.fromJson(previousStateFile.readString());
            SyncState.fromJson(targetStateFile.readString());
            writeDurable(journal, prepared);
        } catch (Throwable failure) {
            transactionDirectory.deleteDirectory();
            if (failure instanceof IOException) throw (IOException) failure;
            throw new IOException("Could not prepare the import transaction.", failure);
        }

        Seq<ExportManager.Setting> localSettings = archives.captureLocalSettings();
        try {
            phase(applying);
            clearManagedData();
            for (String name : ExportManager.managedNames) {
                archives.copyTree(incomingDirectory.child(name), dataDirectory.child(name));
            }
            archives.restoreLocalSettings(localSettings);
            phase(dataApplied);
            persist(targetState);
            phase(committed);
        } catch (Throwable failure) {
            try {
                phase("ROLLING_BACK");
                restorePrevious();
                archives.restoreLocalSettings(localSettings);
                persist(previousState);
                phase(rolledBack);
                finish();
            } catch (Throwable rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            if (failure instanceof IOException) throw (IOException) failure;
            throw new IOException("Import failed and rollback was attempted.", failure);
        }
        finish();
    }

    private void phase(String name) throws IOException {
        writeDurable(transactionDirectory.child(name), name);
    }

    private void finish() throws IOException {
        Fi garbage = transactionDirectory.sibling("mas-transaction-finished");
        if (garbage.exists()) garbage.deleteDirectory();
        if (!transactionDirectory.file().renameTo(garbage.file())) throw new IOException("Cannot finalize import transaction.");
        garbage.deleteDirectory();
    }

    private void persist(SyncState state) throws IOException {
        state.save();
        if (state.localDirty) SyncState.markDirty();
        else SyncState.clearDirty();
    }

    private void clearManagedData() throws IOException {
        for (String name : ExportManager.managedNames) {
            Fi path = dataDirectory.child(name);
            if (path.isDirectory()) path.deleteDirectory();
            else path.delete();
            if (path.exists()) throw new IOException("Cannot clear managed path: " + name);
        }
    }

    private void restorePrevious() throws IOException {
        archives.validateArchive(previousArchive);
        if (restoreDirectory.exists()) restoreDirectory.deleteDirectory();
        restoreDirectory.mkdirs();
        archives.extractArchive(previousArchive, restoreDirectory);
        archives.validateManagedTree(restoreDirectory);
        clearManagedData();
        for (String name : ExportManager.managedNames) {
            archives.copyTree(restoreDirectory.child(name), dataDirectory.child(name));
        }
    }

    private void restorePreviousState() throws IOException {
        if (previousStateFile.exists()) persist(SyncState.fromJson(previousStateFile.readString()));
    }

    private void writeDurable(Fi file, String value) throws IOException {
        file.parent().mkdirs();
        try (FileOutputStream output = new FileOutputStream(file.file())) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
            output.getFD().sync();
        }
    }
}

package mas;

import arc.files.Fi;
import mindustry.io.SaveIO;
import mindustry.io.SaveMeta;
import mindustry.io.SaveVersion;
import mindustry.ui.dialogs.PausedDialog;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

final class LocalSectorSave {
    final String entry;
    final String sha256;

    LocalSectorSave(Fi primary) throws IOException {
        entry = "saves/" + primary.name();
        try (InputStream input = primary.read()) {
            sha256 = Hashing.digest(input).sha256;
        }
    }

    void verify(CampaignReview archive) throws IOException {
        if (!sha256.equals(archive.files.get(entry)))
            throw new IOException("Sector checksum differs from the confirmed local save.");
    }

    static boolean fromExitDialog() {
        // 159.7 gives SaveWriteEvent neither a target nor a reason. Only the native
        // exit callback identifies this write even when an autosave runs in the same frame.
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            if (PausedDialog.class.getName().equals(frame.getClassName())) return true;
        }
        return false;
    }

    static boolean confirmed(Fi primary, SaveMeta before, SaveMeta after) {
        if (after == null || after == before) return false;
        // SaveIO.getMeta(Fi) can fall back to the previous save. Read the primary
        // directly and consume the compressed stream through its final checksum.
        try (DataInputStream in = SaveIO.getStream(primary)) {
            SaveIO.readHeader(in);
            SaveVersion version = SaveIO.getSaveWriter(in.readInt());
            if (version == null || !version.getMeta(in).tags.equals(after.tags)) return false;
            byte[] buffer = new byte[8192];
            while (in.read(buffer) != -1) { /* verify through EOF */ }
            return true;
        } catch (IOException | RuntimeException invalid) {
            return false;
        }
    }
}

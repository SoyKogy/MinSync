package mas;

import arc.util.serialization.Base64Coder;
import arc.util.serialization.JsonValue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

/** Index evidence for a specific publication. Availability in Syncthing 2.1.7 includes ignored remote files. */
final class DeliveryPublication {
    final SyncManifest manifest;
    final SyncStore store;
    private final String prefix, zip, json;

    DeliveryPublication(SyncManifest manifest, SyncStore store, String child) {
        this.manifest = manifest;
        this.store = store;
        prefix = child.isEmpty() ? "" : child + "/";
        zip = manifest.producerRole + "/" + manifest.payloadName;
        json = zip.substring(0, zip.length() - 4) + ".json";
    }

    boolean advertised(DeliveryConnection connection) throws IOException {
        String text = store.readString(json);
        byte[] bytes = publishedManifestBytes(text);
        if (bytes == null) return false;
        String query = "db/file?folder=" + URLEncoder.encode(connection.folder, "UTF-8") + "&file=";
        JsonValue manifestIndex = connection.get(query + URLEncoder.encode(prefix + json, "UTF-8"));
        String manifestHash = new String(Base64Coder.encode(Hashing.sha256().digest(Hashing.sha256().digest(bytes))));
        if (!matches(manifestIndex, prefix + json, bytes.length, 1, manifestHash, connection.receiver)) return false;
        JsonValue zipIndex = connection.get(query + URLEncoder.encode(prefix + zip, "UTF-8"));
        JsonValue local = zipIndex.get("local");
        int blocks = local == null ? 0 : local.getInt("numBlocks", 0);
        String zipHash;
        try (InputStream in = store.read(zip)) {
            zipHash = blocksHash(in, manifest.payloadSize, manifest.sha256, blocks);
        }
        return zipHash != null && matches(zipIndex, prefix + zip, manifest.payloadSize, blocks, zipHash, connection.receiver)
                && text.equals(store.readString(json));
    }

    byte[] publishedManifestBytes(String text) {
        SyncManifest written = SyncManifest.fromJson(text);
        if (!SyncCoordinator.equivalentRevision(manifest, written)) return null;
        return text.getBytes(StandardCharsets.UTF_8);
    }

    static boolean matches(JsonValue index, String path, long size, int blocks, String hash, String receiver) {
        JsonValue local = index.get("local"), global = index.get("global"), available = index.get("availability");
        if (available == null || !available.isArray()) return false;
        for (JsonValue entry : new JsonValue[]{local, global}) {
            if (entry == null || !entry.isObject() || !path.equals(entry.getString("name", "").replace('\\', '/'))
                    || !"FILE_INFO_TYPE_FILE".equals(entry.getString("type", "")) || entry.getLong("size", -1) != size
                    || entry.getInt("numBlocks", 0) != blocks || !hash.equals(entry.getString("blocksHash", ""))
                    || entry.getBoolean("deleted", true) || entry.getBoolean("invalid", true)
                    || entry.getBoolean("ignored", true) || entry.getBoolean("mustRescan", true)) return false;
        }
        JsonValue version = local.get("version"), other = global.get("version");
        if (version == null || !version.isArray() || version.size == 0 || other == null || !other.isArray()
                || !Arrays.equals(version.asStringArray(), other.asStringArray())) return false;
        for (JsonValue device : available) {
            if (receiver.equals(device.getString("id", "")) && !device.getBoolean("fromTemporary", true)) return true;
        }
        return false;
    }

    static String blocksHash(InputStream input, long size, String sha256, int blocks) throws IOException {
        // Syncthing can keep the previous block size when a slot is reused.
        int blockSize = 128 * 1024;
        while (blockSize <= 16 * 1024 * 1024 && (size + blockSize - 1) / blockSize != blocks) blockSize *= 2;
        if (size <= 0 || blocks <= 0 || blockSize > 16 * 1024 * 1024) return null;
        MessageDigest file = Hashing.sha256(), block = Hashing.sha256(), list = Hashing.sha256();
        byte[] buffer = new byte[8192];
        int inBlock = 0;
        long total = 0;
        int read;
        while ((read = input.read(buffer, 0, Math.min(buffer.length, blockSize - inBlock))) != -1) {
            total += read;
            if (total > size) return null;
            file.update(buffer, 0, read);
            block.update(buffer, 0, read);
            inBlock += read;
            if (inBlock == blockSize) {
                list.update(block.digest());
                inBlock = 0;
            }
        }
        if (total != size || !sha256.equals(Hashing.hex(file.digest()))) return null;
        if (inBlock > 0) list.update(block.digest());
        return new String(Base64Coder.encode(list.digest()));
    }
}

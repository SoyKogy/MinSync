package mas;

import arc.Core;
import arc.Settings;
import arc.files.Fi;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Identifies the playable content independently of ZIP timestamps and device settings. */
final class CampaignReview {
    final String fingerprint;
    final int saves;
    final Map<String, String> files;
    final int unlocks;
    final Fi archive;

    private CampaignReview(String fingerprint, int saves, Map<String, String> files, int unlocks, Fi archive) {
        this.fingerprint = fingerprint;
        this.saves = saves;
        this.files = files;
        this.unlocks = unlocks;
        this.archive = archive;
    }

    static CampaignReview local() throws IOException {
        Map<String, String> entries = new TreeMap<>();
        for (String name : ExportManager.managedNames) {
            if (!"settings.bin".equals(name)) collect(Core.settings.getDataDirectory().child(name), name, entries);
        }
        return summarize(entries, Core.settings, null);
    }

    private static CampaignReview summarize(Map<String, String> entries, Settings settings, Fi archive) throws IOException {
        int unlocks = 0;
        for (String key : settings.keys()) {
            if (ExportManager.shouldPreserveLocalSetting(key)) continue;
            Object value = settings.get(key, null);
            if (key.endsWith("-unlocked") && Boolean.TRUE.equals(value)) unlocks++;
            String encoded = value instanceof byte[] ? digest((byte[])value) : value.getClass().getName() + ":" + value;
            entries.put("setting/" + key, encoded);
        }
        StringBuilder content = new StringBuilder();
        int saves = 0;
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            String name = entry.getKey(), value = entry.getValue();
            content.append(name.length()).append(':').append(name).append(value.length()).append(':').append(value);
            if (isSave(name)) saves++;
        }
        return new CampaignReview(digest(content.toString().getBytes(StandardCharsets.UTF_8)), saves, entries, unlocks, archive);
    }

    private static void collect(Fi file, String name, Map<String, String> entries) throws IOException {
        if (!file.exists()) return;
        if (file.isDirectory()) {
            for (Fi child : file.list()) collect(child, name + "/" + child.name(), entries);
        } else {
            try (InputStream input = file.read()) {
                entries.put(name, Hashing.digest(input).sha256);
            }
        }
    }

    static CampaignReview archived(Fi archive) throws IOException {
        Map<String, String> files = new TreeMap<>();
        Settings settings = new Settings();
        Fi temporary = archive.sibling("review-settings.bin");
        try (ZipFile zip = new ZipFile(archive.file())) {
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                try (InputStream input = zip.getInputStream(entry)) {
                    if ("settings.bin".equals(entry.getName())) {
                        try (java.io.OutputStream out = temporary.write(false)) { Hashing.copy(input, out); }
                        settings.loadValues(temporary);
                    } else files.put(entry.getName(), Hashing.digest(input).sha256);
                }
            }
        } finally {
            temporary.delete();
        }
        return summarize(files, settings, archive);
    }

    String changedSaves(CampaignReview other) {
        StringBuilder names = new StringBuilder();
        int shown = 0;
        for (Map.Entry<String, String> file : files.entrySet()) {
            if (!isSave(file.getKey()) || file.getValue().equals(other.files.get(file.getKey()))) continue;
            if (shown++ == 5) { names.append(" …"); break; }
            if (names.length() > 0) names.append('\n');
            String name = file.getKey();
            names.append(name.substring(6, name.length() - 5).replace("[", "[["));
            try (ZipFile zip = archive == null ? null : new ZipFile(archive.file());
                 InputStream input = zip == null ? Core.settings.getDataDirectory().child(name).read() : zip.getInputStream(zip.getEntry(name));
                 java.io.DataInputStream data = new java.io.DataInputStream(new java.util.zip.InflaterInputStream(input))) {
                mindustry.io.SaveMeta meta = mindustry.io.SaveIO.getMeta(data);
                long seconds = Math.max(0L, meta.timePlayed / 1000);
                String time = String.format(java.util.Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
                names.append(Core.bundle.format("mas-review-meta", meta.wave, time));
            } catch (IOException | RuntimeException unavailable) {
                // Saves from custom modes can lack readable metadata. Keep the identifying name.
            }
        }
        return names.length() == 0 ? "—" : names.toString();
    }

    static boolean isSave(String name) {
        return name.startsWith("saves/") && name.endsWith(".msav") && !name.endsWith("-backup.msav");
    }

    private static String digest(byte[] value) throws IOException {
        return Hashing.digest(new ByteArrayInputStream(value)).sha256;
    }
}

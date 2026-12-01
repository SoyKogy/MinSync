package mas;

import arc.Core;
import arc.files.Fi;
import arc.struct.Seq;
import arc.util.io.Streams;

import java.io.IOException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static arc.Core.settings;
import static mindustry.Vars.assetCacheDirectory;
import static mindustry.Vars.customMapDirectory;
import static mindustry.Vars.saveDirectory;
import static mindustry.Vars.schematicDirectory;

final class ExportManager {
    private static final long maxExtractedSize = 2L * 1024L * 1024L * 1024L;
    private static final int maxEntries = 10000;

    static final String[] managedNames = {
            "settings.bin",
            "saves",
            "maps",
            "schematics",
            "assetCache"
    };

    static final class Setting {
        private final String key;
        private final Object value;

        Setting(String key) {
            this.key = key;
            value = Core.settings.get(key, Core.settings.getDefault(key));
        }

        void apply() {
            Core.settings.put(key, value);
        }
    }

    Seq<Setting> captureLocalSettings() {
        Seq<Setting> backup = new Seq<>();
        for (String setting : Core.settings.keys()) {
            if (shouldPreserveLocalSetting(setting)) {
                backup.add(new Setting(setting));
            }
        }
        return backup;
    }

    static boolean shouldPreserveLocalSetting(String setting) {
        if (setting.startsWith("req-") || setting.contains("unlocked") || setting.contains("campaign") || setting.contains("last")) {
            return false;
        }
        int sector = setting.lastIndexOf("-s-");
        if (sector > 0 && setting.endsWith("-info")) {
            String id = setting.substring(sector + 3, setting.length() - 5);
            boolean numeric = !id.isEmpty();
            for (int i = 0; i < id.length(); i++) {
                if (!Character.isDigit(id.charAt(i))) numeric = false;
            }
            if (numeric) return false;
        }
        return true;
    }

    void restoreLocalSettings(Seq<Setting> backup) {
        settings.clear();
        settings.load();
        Seq<String> deviceKeys = new Seq<>();
        for (String key : settings.keys()) if (shouldPreserveLocalSetting(key)) deviceKeys.add(key);
        for (String key : deviceKeys) settings.remove(key);
        for (Setting setting : backup) setting.apply();
        settings.forceSave();
    }

    void createArchive(Fi destination) throws IOException {
        settings.forceSave();
        createArchive(settings.getDataDirectory(), destination);
    }

    void createArchive(Fi sourceDirectory, Fi destination) throws IOException {
        Seq<Fi> files = new Seq<>();
        files.add(sourceDirectory.child("settings.bin"));
        for (String name : managedNames) {
            if (!name.equals("settings.bin")) addTree(files, sourceDirectory.child(name));
        }

        String base = sourceDirectory.path();
        files.sort((left, right) -> left.path().compareTo(right.path()));
        destination.parent().mkdirs();
        try (OutputStream output = destination.write(false, 8192); ZipOutputStream zip = new ZipOutputStream(output)) {
            for (Fi file : files) {
                String path = file.path().substring(base.length()).replace('\\', '/');
                if (path.startsWith("/")) path = path.substring(1);
                if (file.isDirectory() && !path.endsWith("/")) path += "/";
                ZipEntry entry = new ZipEntry(path);
                entry.setTime(0L);
                zip.putNextEntry(entry);
                if (!file.isDirectory()) {
                    try (InputStream input = file.read()) {
                        Streams.copy(input, zip);
                    }
                }
                zip.closeEntry();
            }
        }
    }

    /** Build a player-facing restore ZIP without carrying a device's live sync configuration. */
    void createRecoveryCopy(Fi archive, Fi destination) throws IOException {
        Fi work = archive.sibling("recovery-export");
        try {
            validateArchive(archive);
            work.mkdirs();
            extractArchive(archive, work);
            Fi preferences = work.child("settings.bin");
            new arc.Settings() {
                void detachPairing() throws IOException {
                    setDataDirectory(work);
                    loadValues(preferences);
                    for (String key : new java.util.ArrayList<>(values.keySet())) {
                        if (key.startsWith("mas-")) remove(key);
                    }
                    try {
                        saveValues();
                    } finally {
                        // Arc schedules a settings backup on its writer thread.
                        executor.shutdown();
                        try {
                            if (!executor.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS))
                                throw new IOException("Restore preferences could not be saved.");
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Interrupted while saving restore preferences.", interrupted);
                        }
                    }
                }
            }.detachPairing();
            createArchive(work, destination);
            validateArchive(destination);
            if (!CampaignReview.archived(archive).fingerprint.equals(CampaignReview.archived(destination).fingerprint))
                throw new IOException("Recovery copy differs from the backed-up campaign.");
        } finally {
            work.deleteDirectory();
        }
    }

    void validateManagedTree(Fi root) throws IOException {
        Fi settingsFile = root.child("settings.bin");
        if (!settingsFile.exists() || settingsFile.isDirectory()) throw new IOException("Rollback settings are missing.");
        for (String name : managedNames) {
            if (name.equals("settings.bin")) continue;
            Fi directory = root.child(name);
            if (!directory.exists() || !directory.isDirectory()) throw new IOException("Rollback folder is missing: " + name);
        }
    }

    void validateArchive(Fi archive) throws IOException {
        boolean hasSettings = false;
        Set<String> roots = new HashSet<>();
        int entries = 0;
        long totalSize = 0;
        Set<String> names = new HashSet<>();
        byte[] buffer = new byte[8192];

        try (ZipFile zip = new ZipFile(archive.file())) {
            Enumeration<? extends ZipEntry> zipEntries = zip.entries();
            while (zipEntries.hasMoreElements()) {
                ZipEntry entry = zipEntries.nextElement();
                String path = checkedPath(entry.getName());
                if (!names.add(path.toLowerCase(Locale.ROOT))) throw new IOException("Duplicate ZIP entry: " + path);
                if (++entries > maxEntries) throw new IOException("Too many files in sync package.");
                if (path.equals("settings.bin")) hasSettings = true;
                if (path.equals("saves/") || path.equals("maps/") || path.equals("schematics/") || path.equals("assetCache/")) roots.add(path);
                if (!entry.isDirectory()) {
                    try (InputStream input = zip.getInputStream(entry)) {
                        int read;
                        while ((read = input.read(buffer)) != -1) {
                            totalSize += read;
                            if (totalSize > maxExtractedSize) throw new IOException("Sync package is too large.");
                        }
                    }
                }
            }
        }

        if (!hasSettings) throw new IOException("settings.bin is missing from sync package.");
        if (roots.size() != 4) throw new IOException("Sync package does not declare the complete managed scope.");
    }

    void extractArchive(Fi archive, Fi destination) throws IOException {
        byte[] buffer = new byte[8192];
        long totalSize = 0;
        int entries = 0;
        Set<String> names = new HashSet<>();

        try (InputStream input = archive.read(); ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String path = checkedPath(entry.getName());
                if (!names.add(path.toLowerCase(Locale.ROOT))) throw new IOException("Duplicate ZIP entry: " + path);
                if (++entries > maxEntries) throw new IOException("Too many files in sync package.");
                Fi target = destination.child(path);
                if (entry.isDirectory()) {
                    target.mkdirs();
                } else {
                    target.parent().mkdirs();
                    try (OutputStream output = target.write(false, 8192)) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            totalSize += read;
                            if (totalSize > maxExtractedSize) throw new IOException("Sync package is too large.");
                            output.write(buffer, 0, read);
                        }
                    }
                }
                zip.closeEntry();
            }
        }
    }

    private String checkedPath(String rawPath) throws IOException {
        String path = rawPath.replace('\\', '/');
        if (path.startsWith("/") || path.contains("../") || path.equals("..") || path.contains(":")) {
            throw new IOException("Unsafe ZIP path: " + rawPath);
        }
        String withoutTrailingSlash = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        for (String segment : withoutTrailingSlash.split("/")) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw new IOException("Unsafe ZIP path: " + rawPath);
            }
        }
        boolean allowed = path.equals("settings.bin")
                || path.equals("saves/") || path.startsWith("saves/")
                || path.equals("maps/") || path.startsWith("maps/")
                || path.equals("schematics/") || path.startsWith("schematics/")
                || path.equals("assetCache/") || path.startsWith("assetCache/");
        if (!allowed) throw new IOException("Unexpected ZIP entry: " + rawPath);
        return path;
    }

    void copyTree(Fi source, Fi destination) throws IOException {
        if (!source.exists()) return;
        if (source.isDirectory()) {
            destination.mkdirs();
            for (Fi child : source.list()) copyTree(child, destination.child(child.name()));
        } else {
            destination.parent().mkdirs();
            try (FileInputStream input = new FileInputStream(source.file()); FileOutputStream output = new FileOutputStream(destination.file())) {
                Streams.copy(input, output);
                output.getFD().sync();
            }
        }
    }

    private void addTree(Seq<Fi> files, Fi root) {
        if (!root.exists()) root.mkdirs();
        files.add(root);
        for (Fi child : root.list()) {
            if (child.isDirectory()) addTree(files, child);
            else files.add(child);
        }
    }
}

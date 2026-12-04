package mas;

import arc.files.Fi;
import arc.struct.Seq;

import java.io.IOException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

final class DesktopSyncStore implements SyncStore {
    private final Fi root;
    private final File rootFile;

    static void replacePrivateFile(Fi temporary, Fi target) throws IOException {
        java.nio.file.Files.move(temporary.file().toPath(), target.file().toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    DesktopSyncStore(String path) throws IOException {
        rootFile = new File(path).getCanonicalFile();
        if (!rootFile.isAbsolute()) throw new IOException("Sync folder must be an absolute path.");
        root = new Fi(rootFile);
    }

    private Fi file(String path) throws IOException {
        String normalized = path.replace('\\', '/');
        for (String segment : normalized.split("/")) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) throw new IOException("Invalid sync path: " + path);
        }
        File target = new File(rootFile, normalized).getCanonicalFile();
        String rootPath = rootFile.getPath();
        String targetPath = target.getPath();
        if (!targetPath.startsWith(rootPath + File.separator)) throw new IOException("Sync path escapes its root: " + path);
        return new Fi(target);
    }

    @Override
    public InputStream read(String path) throws IOException {
        return file(path).read();
    }

    @Override
    public OutputStream write(String path, String mimeType) throws IOException {
        Fi file = file(path);
        file.parent().mkdirs();
        return new FileOutputStream(file.file()) {
            @Override
            public void close() throws IOException {
                try {
                    getFD().sync();
                } finally {
                    super.close();
                }
            }
        };
    }

    @Override
    public boolean exists(String path) throws IOException {
        return file(path).exists();
    }

    @Override
    public long size(String path) throws IOException {
        return file(path).length();
    }

    @Override
    public Seq<String> list(String path) throws IOException {
        Seq<String> result = new Seq<>();
        Fi directory = path.isEmpty() ? root : file(path);
        if (directory.exists()) {
            for (Fi child : directory.list()) result.add(child.name());
        }
        return result;
    }

    @Override
    public void delete(String path) throws IOException {
        Fi file = file(path);
        if (file.isDirectory()) file.deleteDirectory();
        else file.delete();
        if (file.exists()) throw new IOException("Cannot delete sync path: " + path);
    }
}

package mas;

import arc.struct.Seq;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Keep the same protocol layout behind a desktop folder or an Android tree grant. */
final class SharedSubfolder implements SyncStore {
    private final SyncStore parent;
    private final String name;

    SharedSubfolder(SyncStore parent, String name) throws IOException {
        if (!name.equals("MinSync") && !name.equals("AutoSync")) throw new IOException("Unknown shared folder.");
        this.parent = parent;
        this.name = name;
    }

    public InputStream read(String path) throws IOException { return parent.read(name + "/" + path); }
    public OutputStream write(String path, String mime) throws IOException { return parent.write(name + "/" + path, mime); }
    public boolean exists(String path) throws IOException { return parent.exists(name + "/" + path); }
    public long size(String path) throws IOException { return parent.size(name + "/" + path); }
    public Seq<String> list(String path) throws IOException { return parent.list(path.isEmpty() ? name : name + "/" + path); }
    public void delete(String path) throws IOException { parent.delete(name + "/" + path); }
}

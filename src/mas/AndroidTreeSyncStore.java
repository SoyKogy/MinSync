package mas;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import arc.Core;
import arc.backend.android.AndroidApplication;
import arc.struct.Seq;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

final class AndroidTreeSyncStore implements SyncStore {
    private final ContentResolver resolver;
    private final Uri treeUri;
    private final Uri rootUri;

    AndroidTreeSyncStore(String rawUri) throws IOException {
        AndroidApplication app = (AndroidApplication) Core.app;
        resolver = app.getContentResolver();
        try {
            treeUri = Uri.parse(rawUri);
            rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri));
        } catch (RuntimeException e) {
            throw new IOException("The selected Android location is not a folder. Select it again.", e);
        }
        boolean permission = false;
        for (UriPermission grant : resolver.getPersistedUriPermissions()) {
            if (grant.getUri().equals(treeUri) && grant.isReadPermission() && grant.isWritePermission()) {
                permission = true;
                break;
            }
        }
        if (!permission) throw new IOException("Android folder permission expired. Select the folder again.");
    }

    static java.io.File privateDirectory() {
        return ((AndroidApplication) Core.app).getFilesDir();
    }

    static java.io.File noBackupDirectory() {
        return ((AndroidApplication) Core.app).getNoBackupFilesDir();
    }

    static boolean openSyncthingFork() {
        Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        for (String app : new String[]{"com.github.catfriend1.syncthingfork", "com.github.catfriend1.syncthingandroid"}) {
            try {
                ((AndroidApplication) Core.app).startActivity(launch.setPackage(app));
                return true;
            } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
                // The current and earlier releases use different application IDs.
            }
        }
        return false;
    }

    static void enterApiKey(String title, arc.func.Cons<String> accepted) {
        AndroidApplication activity = (AndroidApplication)Core.app;
        activity.runOnUiThread(() -> {
            android.widget.EditText input = new android.widget.EditText(activity);
            input.setSingleLine(true);
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            new android.app.AlertDialog.Builder(activity).setTitle(title).setView(input)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                        String value = input.getText().toString();
                        input.getText().clear();
                        Core.app.post(() -> accepted.get(value));
                    }).show();
        });
    }

    static String identity(String rawUri) throws IOException {
        try {
            Uri uri = Uri.parse(rawUri);
            return "android:" + uri.getAuthority() + ":" + DocumentsContract.getTreeDocumentId(uri);
        } catch (RuntimeException e) {
            throw new IOException("Invalid Android folder identity.", e);
        }
    }

    static String folderCaption(String location) {
        try {
            Uri tree = Uri.parse(location);
            String id = DocumentsContract.getTreeDocumentId(tree);
            if ("com.android.externalstorage.documents".equals(tree.getAuthority())) {
                int volume = id.indexOf(':');
                if (volume >= 0 && volume + 1 < id.length())
                    return id.startsWith("primary:") ? id.substring(volume + 1) : id.substring(0, volume + 1) + "/" + id.substring(volume + 1);
            }
            Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, id);
            ContentResolver resolver = ((AndroidApplication)Core.app).getContentResolver();
            try (Cursor rows = resolver.query(root, new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (rows != null && rows.moveToFirst() && !rows.isNull(0)) {
                    String name = rows.getString(0);
                    if (!name.trim().isEmpty()) return name;
                }
            }
        } catch (RuntimeException unavailable) { /* Some providers cannot supply a display name. */ }
        return Core.bundle.get("mas-folder-name-unavailable");
    }

    static boolean overlaps(String first, String second) throws IOException {
        String a = identity(first);
        String b = identity(second);
        int aSeparator = a.indexOf(':', "android:".length());
        int bSeparator = b.indexOf(':', "android:".length());
        if (!a.substring(0, aSeparator).equals(b.substring(0, bSeparator))) return false;
        String aId = a.substring(aSeparator + 1).replace('\\', '/');
        String bId = b.substring(bSeparator + 1).replace('\\', '/');
        return descendant(aId, bId) || descendant(bId, aId);
    }

    static boolean isStorageRoot(String rawUri) throws IOException {
        String id = identity(rawUri);
        int separator = id.indexOf(':', "android:".length());
        String documentId = id.substring(separator + 1);
        return documentId.isEmpty() || documentId.endsWith(":");
    }

    private static boolean descendant(String parent, String child) {
        if (parent.equals(child)) return true;
        return child.startsWith(parent + (parent.endsWith(":") ? "" : "/"));
    }

    private String[] parts(String path) throws IOException {
        String normalized = path.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains("../") || normalized.equals("..") || normalized.contains(":")) {
            throw new IOException("Invalid sync path: " + path);
        }
        if (normalized.isEmpty()) return new String[0];
        String[] parts = normalized.split("/");
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) throw new IOException("Invalid sync path: " + path);
        }
        return parts;
    }

    private Uri findChild(Uri parent, String name, boolean requireDirectory) throws IOException {
        String parentId = DocumentsContract.getDocumentId(parent);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
        String[] projection = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE};
        try (Cursor cursor = resolver.query(children, projection, null, null, null)) {
            if (cursor == null) throw new IOException("Cannot list Android folder. Check storage permission.");
            int idColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE);
            Uri match = null;
            while (cursor.moveToNext()) {
                if (name.equals(cursor.getString(nameColumn))) {
                    if (match != null) throw new IOException("Duplicate Android document: " + name);
                    if (requireDirectory && !DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(mimeColumn))) {
                        throw new IOException("Android document is not a folder: " + name);
                    }
                    match = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idColumn));
                }
            }
            return match;
        } catch (RuntimeException e) {
            throw new IOException("Cannot list Android sync folder.", e);
        }
    }

    private Uri resolve(String path, boolean create, String mimeType) throws IOException {
        String[] parts = parts(path);
        Uri current = rootUri;
        for (int i = 0; i < parts.length; i++) {
            boolean last = i == parts.length - 1;
            Uri child = findChild(current, parts[i], !last);
            if (child == null && create) {
                String type = last ? mimeType : DocumentsContract.Document.MIME_TYPE_DIR;
                child = DocumentsContract.createDocument(resolver, current, type, parts[i]);
            }
            if (child == null) return null;
            current = child;
        }
        return current;
    }

    @Override
    public InputStream read(String path) throws IOException {
        Uri uri = resolve(path, false, null);
        if (uri == null) throw new FileNotFoundException(path);
        InputStream input = resolver.openInputStream(uri);
        if (input == null) throw new FileNotFoundException(path);
        return input;
    }

    @Override
    public OutputStream write(String path, String mimeType) throws IOException {
        Uri uri = resolve(path, true, mimeType);
        if (uri == null) throw new IOException("Cannot create Android document: " + path);
        OutputStream output = resolver.openOutputStream(uri, "rwt");
        if (output == null) throw new IOException("Cannot write Android document: " + path);
        return output;
    }

    @Override
    public boolean exists(String path) throws IOException {
        return resolve(path, false, null) != null;
    }

    @Override
    public long size(String path) throws IOException {
        Uri uri = resolve(path, false, null);
        if (uri == null) return -1;
        String[] projection = {DocumentsContract.Document.COLUMN_SIZE};
        try (Cursor cursor = resolver.query(uri, projection, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return -1;
            return cursor.getLong(cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE));
        } catch (RuntimeException e) {
            throw new IOException("Cannot read Android document size.", e);
        }
    }

    @Override
    public Seq<String> list(String path) throws IOException {
        Uri directory = path.isEmpty() ? rootUri : resolve(path, false, null);
        Seq<String> result = new Seq<>();
        if (directory == null) return result;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getDocumentId(directory));
        String[] projection = {DocumentsContract.Document.COLUMN_DISPLAY_NAME};
        try (Cursor cursor = resolver.query(children, projection, null, null, null)) {
            if (cursor == null) throw new IOException("Cannot list Android folder. Check storage permission.");
            int nameColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            while (cursor.moveToNext()) result.add(cursor.getString(nameColumn));
            return result;
        } catch (RuntimeException e) {
            throw new IOException("Cannot list Android documents.", e);
        }
    }

    @Override
    public void delete(String path) throws IOException {
        Uri uri = resolve(path, false, null);
        if (uri != null && !DocumentsContract.deleteDocument(resolver, uri)) {
            throw new IOException("Cannot delete Android document: " + path);
        }
    }
}

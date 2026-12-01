package mas;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import arc.Core;
import arc.backend.android.AndroidApplication;
import arc.func.Cons;
import mindustry.Vars;
import mindustry.ui.dialogs.BaseDialog;
import arc.scene.ui.layout.Table;
import java.io.File;
import java.util.Arrays;

public class FileManager {
    /**
     * Pick a folder used by MAS.
     * On Android, this function makes the tree URI persistent through the Content Resolver system.
     * @param title The title of the native file dialog
     * @param cons File selection listener
     */
    static void showDirectoryChooser(String title, Cons<String> cons) {
        if (Vars.android) {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            AndroidApplication app = (AndroidApplication) Core.app;

            app.addResultListener(i -> app.startActivityForResult(intent, i), (code, in) -> {
                if(code == Activity.RESULT_OK && in != null && in.getData() != null){
                    Uri uri = in.getData();

                    try {
                        final int requiredFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
                        final int takeFlags = in.getFlags() & requiredFlags;
                        if (takeFlags != requiredFlags) throw new SecurityException("The selected folder is not writable.");
                        DocumentsContract.getTreeDocumentId(uri);
                        app.getContentResolver().takePersistableUriPermission(uri, takeFlags);
                        Core.app.post(() -> Core.app.post(() -> cons.get(uri.toString())));
                    } catch (Throwable failure) {
                        Core.app.post(() -> Vars.ui.showInfo("@mas-insufficient-permissions"));
                    }
                }
            });
        } else {
            new DesktopFolders(title, cons).show();
        }
    }

    private static final class DesktopFolders extends BaseDialog {
        private final Table folders = new Table();
        private File current;

        DesktopFolders(String title, Cons<String> selected) {
            super(title);
            cont.label(() -> current == null ? Core.bundle.get("mas-drives") : current.getAbsolutePath())
                    .wrap().growX().pad(8).row();
            cont.button("@mas-parent", () -> list(current.getParentFile())).disabled(b -> current == null).growX().row();
            cont.pane(folders).grow().row();
            buttons.button("@cancel", this::hide);
            buttons.button("@mas-use-folder", () -> {
                hide();
                selected.get(current.getAbsolutePath());
            }).disabled(b -> current == null || current.getParentFile() == null);
            addCloseListener();
            File home = new File(System.getProperty("user.home"));
            list(home.isDirectory() && home.canRead() ? home : null);
        }

        private void list(File directory) {
            File[] children = directory == null ? File.listRoots() : directory.listFiles(f -> f.isDirectory() && !f.isHidden());
            if (children == null) {
                Vars.ui.showInfo("@mas-insufficient-permissions");
                return;
            }
            current = directory;
            Arrays.sort(children, (a, b) -> a.getPath().compareToIgnoreCase(b.getPath()));
            folders.clearChildren();
            folders.top().left();
            for (File child : children) {
                String label = child.getName().isEmpty() ? child.getPath() : child.getName();
                folders.button(label.replace("[", "[["), mindustry.gen.Icon.folder, () -> list(child))
                        .growX().minHeight(46).row();
            }
        }
    }
}

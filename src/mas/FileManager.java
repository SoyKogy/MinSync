package mas;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import arc.Core;
import arc.backend.android.AndroidApplication;
import arc.func.Cons;
import arc.scene.ui.TextField;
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
        private final TextField path = new TextField();
        private File current;

        DesktopFolders(String title, Cons<String> selected) {
            super(title);
            cont.background(mindustry.ui.Styles.black);
            path.setOnlyFontChars(false);
            path.setMessageText(Core.bundle.get("mas-folder-path"));
            cont.add("@mas-folder-path").color(mindustry.graphics.Pal.accent).left().padBottom(4f).row();
            cont.table(bar -> {
                bar.add(path).growX().minWidth(100f);
                bar.button("@mas-paste-path", mindustry.gen.Icon.paste, () -> {
                    String clipboard = Core.app.getClipboardText();
                    if (clipboard != null && !clipboard.trim().isEmpty()) {
                        path.setText(clipboard.trim());
                        path.setCursorPosition(path.getText().length());
                    }
                }).padLeft(4f);
                bar.button("@mas-open-path", mindustry.gen.Icon.folderOpenSmall, () -> openPath()).padLeft(4f);
            }).growX().row();
            path.setTextFieldListener((field, character) -> { if (character == '\r' || character == '\n') openPath(); });
            cont.button("@mas-parent", mindustry.gen.Icon.upSmall, () -> list(current.getParentFile())).disabled(b -> current == null).growX().row();
            cont.pane(folders).grow().row();
            buttons.button("@cancel", mindustry.gen.Icon.cancelSmall, this::hide);
            buttons.button("@mas-use-folder", mindustry.gen.Icon.okSmall, () -> {
                if (!openPath()) return;
                if (current.getParentFile() == null) {
                    Vars.ui.showInfo("@mas-choose-subfolder");
                    return;
                }
                hide();
                selected.get(current.getAbsolutePath());
            }).disabled(b -> path.getText().trim().isEmpty());
            addCloseListener();
            File home = new File(System.getProperty("user.home"));
            list(home.isDirectory() && home.canRead() ? home : null);
        }

        private boolean openPath() {
            String value = path.getText().trim();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\""))
                value = value.substring(1, value.length() - 1);
            if (value.equals("~") || value.startsWith("~/") || value.startsWith("~\\"))
                value = System.getProperty("user.home") + value.substring(1);
            File target = new File(value);
            if (!target.isAbsolute() || !target.isDirectory()) {
                Vars.ui.showInfo("@mas-invalid-folder-path");
                return false;
            }
            try {
                return list(target.getCanonicalFile());
            } catch (java.io.IOException invalid) {
                Vars.ui.showInfo("@mas-invalid-folder-path");
                return false;
            }
        }

        private boolean list(File directory) {
            File[] children = directory == null ? File.listRoots() : directory.listFiles(f -> f.isDirectory() && !f.isHidden());
            if (children == null) {
                Vars.ui.showInfo("@mas-insufficient-permissions");
                return false;
            }
            current = directory;
            path.setText(directory == null ? "" : directory.getAbsolutePath());
            Arrays.sort(children, (a, b) -> a.getPath().compareToIgnoreCase(b.getPath()));
            folders.clearChildren();
            folders.top().left();
            for (File child : children) {
                String label = child.getName().isEmpty() ? child.getPath() : child.getName();
                folders.button(label.replace("[", "[["), mindustry.gen.Icon.folder, () -> list(child))
                        .growX().minHeight(46).row();
            }
            return true;
        }
    }
}

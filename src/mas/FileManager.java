package mas;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import arc.Core;
import arc.backend.android.AndroidApplication;
import arc.func.Cons;
import mindustry.Vars;
import mindustry.ui.FileChooser;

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
            FileChooser.save("folder")
                    .title(title)
                    .name(Core.bundle.get("mas-folder-placeholder"))
                    .submit(f -> cons.get(f.parent().absolutePath()));
        }
    }
}

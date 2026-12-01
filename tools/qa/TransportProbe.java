package mas;

import arc.Core;
import arc.Settings;
import arc.files.Fi;
import mindustry.core.Version;

import java.io.IOException;

/** Runs a single cold start of the production coordinator against a disposable profile. */
public final class TransportProbe {
    public static void main(String[] args) throws Exception {
        Fi peer = new Fi(args[0]);
        String role = args[1], action = args[2];
        String value = args.length > 3 ? args[3] : "";
        Version.build = 159;
        Version.revision = 7;
        Core.settings = new Settings();
        Core.settings.setDataDirectory(peer.child("profile"));
        Core.settings.setAutosave(false);
        Core.settings.load();
        SyncCoordinator device = new SyncCoordinator(role);
        switch (action) {
            case "link":
                // Imported fixture settings can contain old pairing information.
                Core.settings.remove("mas-sync-location");
                Core.settings.remove("mas-backup-location");
                device.connect(peer.child("shared").absolutePath());
                break;
            case "publish":
                if (device.exportIfEnabled() == null) throw new AssertionError("Expected a publication");
                break;
            case "import":
                if (!device.importIfNeeded()) throw new AssertionError("Expected an import");
                break;
            case "idle":
                if (device.importIfNeeded()) throw new AssertionError("Repeated import");
                break;
            case "edit":
                Core.settings.put("qa-s-42-info", value);
                Core.settings.forceSave();
                device.markLocalDirty();
                break;
            case "check":
                if (!value.equals(Core.settings.getString("qa-s-42-info", "")))
                    throw new AssertionError("Campaign progress differs");
                break;
            case "expect":
                try {
                    device.importIfNeeded();
                } catch (IOException failure) {
                    String key = MindustryAutomaticSync.failureKey(failure);
                    if (!value.equals(key)) throw new AssertionError("Expected " + value + ", got " + key, failure);
                    break;
                }
                throw new AssertionError("Unsafe import or missing diagnostic");
            case "recover-journal":
                // Construction has already completed any interrupted transaction.
                break;
            case "recover":
                new ExportManager().createRecoveryCopy(peer.child("original.zip"), peer.child("restore.zip"));
                break;
            case "choose":
                device.confirm(device.review(), value);
                break;
            default: throw new IllegalArgumentException(action);
        }
    }
}

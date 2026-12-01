package mas;

import mindustry.Vars;

import java.io.IOException;

final class SyncStores {
    interface Opener {
        SyncStore open(String location) throws IOException;
    }
    private SyncStores() {}

    static SyncStore open(String location) throws IOException {
        return Vars.android ? new AndroidTreeSyncStore(location) : new DesktopSyncStore(location);
    }
}

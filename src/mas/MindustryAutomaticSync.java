package mas;

import arc.Core;
import arc.Events;
import arc.util.Log;
import mindustry.Vars;
import mindustry.core.Version;
import mindustry.game.EventType;
import mindustry.mod.Mod;
import mindustry.ui.dialogs.SettingsMenuDialog;
import mindustry.ui.dialogs.BaseDialog;

import static mindustry.Vars.ui;

public class MindustryAutomaticSync extends Mod {
    private SyncCoordinator coordinator;
    private boolean exportPending;
    private boolean exportRunning;

    // Message shown when game has finalized starting
    private String messageKey;
    private String messageDetail;

    static String gameVersion() {
        return Version.buildString();
    }

    public MindustryAutomaticSync() {
        Core.settings.defaults("mas-sync-location", "");
        Core.settings.defaults("mas-backup-location", "");
        Core.settings.defaults("mas-enable-export", false);
        Core.settings.defaults("mas-enable-import", false);
        Core.settings.defaults("mas-status-key", "mas-status-idle");

        try {
            coordinator = new SyncCoordinator();
            if (Vars.clientLoaded && Core.settings.getBool("mas-enable-import")) {
                messageKey = "mas-import-deferred";
                setStatus("mas-status-restart-required");
            } else if (coordinator.importIfNeeded()) {
                messageKey = coordinator.completedDecision == null ? "mas-successful-import"
                        : "queued".equals(coordinator.completedDecision) ? "mas-decision-queued"
                        : coordinator.completedDecision.startsWith("offer-") ? "mas-await-peer" : "mas-resolved";
                setStatus(coordinator.completedDecision == null ? "mas-status-imported" : messageKey);
            } else {
                setStatus(Core.settings.getBool("mas-enable-import") ? "mas-status-up-to-date" : "mas-status-import-disabled");
            }
        } catch (Throwable e) {
            if ("mas-await-peer".equals(failureKey(e))) setStatus("mas-await-peer");
            else messageKey = recordFailure("import", e);
        }

        Events.on(EventType.SaveWriteEvent.class, e -> {
            try {
                if (coordinator != null) coordinator.markLocalDirty();
                queueExport();
            } catch (Throwable failure) {
                String key = recordFailure("save", failure);
                if (ui != null) ui.showInfo(Core.bundle.get(key));
            }
        });
        Events.on(EventType.DisposeEvent.class, e -> exportNow());
        Events.on(EventType.ClientLoadEvent.class, e -> {
            if (messageKey != null) {
                String text = Core.bundle.get(messageKey);
                if (messageDetail != null) text += "\n" + messageDetail;
                Vars.ui.showInfo(text);
            }
        });
    }

    private void queueExport() {
        if (exportPending) return;
        exportPending = true;
        Core.app.post(() -> {
            exportPending = false;
            exportNow();
        });
    }

    private void exportNow() {
        if (coordinator == null || exportRunning) return;
        exportRunning = true;
        try {
            if (coordinator.exportIfEnabled() != null) setStatus("mas-status-exported");
        } catch (Throwable e) {
            String key = recordFailure("export", e);
            if (ui != null) ui.showInfo(Core.bundle.get(key));
        } finally {
            exportRunning = false;
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null) current = current.getCause();
        String message = current.getMessage() == null ? current.toString() : current.getMessage();
        return message.replaceAll("(?i)[a-z]:\\\\[^\\r\\n]+", "<path>")
                .replaceAll("content://\\S+", "<android-folder>");
    }

    private void setStatus(String key) {
        Core.settings.put("mas-status-key", key);
    }

    private String recordFailure(String operation, Throwable error) {
        String key = failureKey(error);
        if ("export".equals(operation) && "mas-peer-pending".equals(key)
                && "mas-review-needed".equals(Core.settings.getString("mas-status-key", ""))) key = "mas-review-needed";
        if (!"mas-status-restart-required".equals(key) && Core.settings.getDataDirectory().child("mas-transaction").exists())
            key = "mas-error-recovery";
        setStatus(key);
        Log.err("MAS @ failed [@/@]: @", operation, key, error.getClass().getSimpleName(), rootMessage(error));
        return key;
    }

    static String failureKey(Throwable error) {
        StringBuilder text = new StringBuilder();
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current.getMessage() != null) text.append(' ').append(current.getMessage().toLowerCase(java.util.Locale.ROOT));
            if (current instanceof SecurityException) text.append(" permission");
        }
        String value = text.toString();
        if (error instanceof SyncCoordinator.Divergence) return "mas-review-needed";
        if (value.contains("awaiting peer decision")) return "mas-await-peer";
        if (value.contains("review expired")) return "mas-review-expired";
        if (value.contains("state is corrupted")) return "mas-error-local-state";
        if (value.contains("decision backup")) return "mas-error-decision-backup";
        if (value.contains("peer pending")) return "mas-peer-pending";
        if (value.contains("full restart required")) return "mas-status-restart-required";
        if (value.contains("permission") || value.contains("access denied")) return "mas-error-permission";
        if (value.contains("no space") || value.contains("not enough space") || value.contains("disk full")
                || value.contains("space left") || value.contains("enospc")) return "mas-error-space";
        if (value.contains("backup in use")) return "mas-backup-busy";
        if (value.contains("multiple sync folders")) return "mas-multiple-folders";
        if (value.contains("original folder identity") || value.contains("different sync folder")) return "mas-original-folder";
        if (value.contains("backup") && !value.contains("checksum")) return "mas-error-backup";
        if (value.contains("conflict")) return "mas-error-conflict";
        if (value.contains("version") || value.contains("protocol") || value.contains("incompatible")) return "mas-error-incompatible";
        if (value.contains("checksum") || value.contains("corrupt")) return "mas-error-checksum";
        if (value.contains("incomplete") || value.contains("missing") || value.contains("unexpected size")) return "mas-error-incomplete";
        if (value.contains("recovery") || value.contains("rollback") || value.contains("transaction")) return "mas-error-recovery";
        if (value.contains("folder") || value.contains("location") || value.contains("root")) return "mas-error-configuration";
        return "mas-error-generic";
    }

    private void retryImport() {
        try {
            if (!Core.settings.getBool("mas-enable-import")) {
                setStatus("mas-status-import-disabled");
                ui.showInfo(Core.bundle.get("mas-status-import-disabled"));
            } else {
                if (coordinator == null) coordinator = new SyncCoordinator();
                if (coordinator.validatePendingImport()) {
                    setStatus("mas-status-ready-restart");
                    ui.showInfo(Core.bundle.get("mas-status-ready-restart"));
                } else {
                    setStatus("mas-status-up-to-date");
                    ui.showInfo(Core.bundle.get("mas-status-up-to-date"));
                }
            }
        } catch (Throwable error) {
            String key = recordFailure("retry", error);
            ui.showInfo(Core.bundle.get(key));
        }
    }

    @Override
    public void init() {
        Vars.ui.settings.addCategory(
                Core.bundle.get("mas-settings"),
                "mas-setting-category",
                this::buildSettings
        );
    }

    public void buildSettings(SettingsMenuDialog.SettingsTable table) {
        table.clearChildren();
        int width = Core.graphics.getWidth();
        String statusKey = Core.settings.getString("mas-status-key", "mas-status-idle");
        table.update(() -> {
            if (Core.graphics.getWidth() != width || !statusKey.equals(Core.settings.getString("mas-status-key", "mas-status-idle")))
                buildSettings(table);
        });
        table.defaults().width(Math.min(430f, width / arc.scene.ui.layout.Scl.scl() * 0.82f)).pad(4f);
        boolean linked = !Core.settings.getString("mas-sync-location", "").isEmpty();
        boolean showStatus = linked || "mas-error-local-state".equals(statusKey) || "mas-error-recovery".equals(statusKey);
        table.table(mindustry.ui.Styles.black8, panel -> {
            panel.margin(12f);
            panel.defaults().growX().left();
            panel.add("MinSync").color(mindustry.graphics.Pal.accent).row();
            panel.add(showStatus ? "@mas-status-title" : "@mas-setup").padTop(6f).row();
            panel.add(showStatus ? Core.bundle.get(statusKey, Core.bundle.get("mas-status-idle")) : Core.bundle.get("mas-setup-help"))
                    .wrap().color(arc.graphics.Color.lightGray).padTop(6f).row();
        }).row();
        if (!linked) {
            table.button("@mas-connect", mindustry.gen.Icon.folder, () -> chooseShared(table)).minHeight(52f).row();
            table.button("@mas-backups", mindustry.gen.Icon.download, this::showBackups).minHeight(48f).row();
            return;
        }
        if (coordinator != null && coordinator.canReconsider()
                && ("mas-error-decision-backup".equals(statusKey) || "mas-review-expired".equals(statusKey))) {
            table.button("@mas-reconsider", () -> {
                if (!Vars.state.isMenu()) { ui.showInfo(Core.bundle.get("mas-review-menu")); return; }
                ui.showConfirm(Core.bundle.get("mas-reconsider"), Core.bundle.get("mas-reconsider-confirm"), () -> {
                    try {
                        coordinator.reconsider();
                        setStatus("mas-review-needed");
                        openReview(table);
                    } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("review", error))); }
                    buildSettings(table);
                });
            }).minHeight(48f).row();
        } else if ("mas-review-needed".equals(statusKey) || "mas-review-expired".equals(statusKey)) {
            table.button("@mas-review", () -> openReview(table)).minHeight(48f).row();
        }
        table.button("@mas-retry", () -> {
            retryImport();
            buildSettings(table);
        }).minHeight(48f).row();
        table.button("@mas-backups", mindustry.gen.Icon.download, this::showBackups).minHeight(48f).row();
        table.button("@mas-options", mindustry.gen.Icon.settings, () -> options(table)).minHeight(48f).row();
    }

    private void chooseShared(SettingsMenuDialog.SettingsTable table) {
        FileManager.showDirectoryChooser(Core.bundle.get("mas-choose-sync-folder"), location -> {
            try {
                if (coordinator == null) coordinator = new SyncCoordinator();
                coordinator.connect(location);
                if (!Core.settings.getBool("mas-enable-import")) setStatus("mas-status-import-disabled");
                else setStatus(coordinator.validatePendingImport() ? "mas-status-ready-restart" : "mas-linked");
            } catch (Throwable error) {
                ui.showInfo(Core.bundle.get(recordFailure("connect", error)));
            }
            buildSettings(table);
        });
    }

    private void options(SettingsMenuDialog.SettingsTable table) {
        BaseDialog dialog = new BaseDialog("@mas-options");
        dialog.cont.pane(body -> {
            body.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.87f)).pad(5f).left();
            for (String key : new String[]{"mas-enable-import", "mas-enable-export"}) {
                body.check(Core.bundle.get("setting." + key + ".name"), Core.settings.getBool(key), enabled -> {
                    Core.settings.put(key, enabled);
                    if (key.equals("mas-enable-import") && !Core.settings.getString("mas-status-key", "").startsWith("mas-review-"))
                        setStatus(enabled ? "mas-status-restart-required" : "mas-status-import-disabled");
                    buildSettings(table);
                }).row();
            }
            body.button("@mas-choose-sync-folder", () -> { dialog.hide(); chooseShared(table); }).row();
            body.button("@mas-choose-backup-location", () -> FileManager.showDirectoryChooser(
                    Core.bundle.get("mas-choose-backup-folder"), location -> {
                try {
                    if (coordinator == null) coordinator = new SyncCoordinator();
                    coordinator.chooseBackup(location);
                    dialog.hide();
                } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("backup folder", error))); }
            })).row();
            if (!Core.settings.getString("mas-backup-location", "").isEmpty()) {
                body.button("@mas-default-backups", () -> {
                    try {
                        if (coordinator == null) coordinator = new SyncCoordinator();
                        coordinator.chooseBackup("");
                        dialog.hide();
                    } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("backup folder", error))); }
                }).row();
            }
        });
        dialog.addCloseButton();
        dialog.show();
    }

    private void showBackups() {
        try {
            SyncStore store = SyncCoordinator.configuredBackups(SyncStores::open);
            BaseDialog dialog = new BaseDialog("@mas-backups");
            arc.scene.ui.layout.Table body = new arc.scene.ui.layout.Table();
            body.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.82f)).pad(5f);
            body.add(Core.settings.getString("mas-backup-location", "").isEmpty()
                    ? "@mas-backup-auto" : "@mas-backup-custom").wrap().left().row();
            boolean any = false;
            for (String group : new String[]{"AutoSync", "Conflicts"}) {
                boolean heading = false;
                arc.struct.Seq<String> names = store.list(group).sort().reverse();
                for (String name : names) {
                    String label;
                    if (group.equals("AutoSync") && SyncCoordinator.completedBackup(name, names)) {
                        long time = Long.parseLong(name.substring(11, 24));
                        label = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, Core.bundle.getLocale()).format(new java.util.Date(time));
                    } else if (group.equals("Conflicts") && name.matches("[0-9]{19}-[0-9a-f-]{36}-(pc|android)\\.zip")) {
                        if (!names.contains(name.substring(0, 57) + "record.json")) continue;
                        label = "#" + Long.parseLong(name.substring(0, 19)) + " · " + (name.endsWith("pc.zip") ? "PC" : "Android");
                    } else continue;
                    if (!heading) {
                        body.add(group.equals("AutoSync") ? "@mas-before-import" : "@mas-compared")
                                .color(mindustry.graphics.Pal.accent).left().row();
                        heading = true;
                    }
                    any = true;
                    String exportName = group.equals("AutoSync") ? name.substring(0, 24) : "campaign-" + label.replace(" · ", "-").substring(1);
                    body.button(label, mindustry.gen.Icon.download, () -> mindustry.ui.FileChooser.export("MinSync-" + exportName, "zip", file -> {
                        arc.files.Fi copy = Core.settings.getDataDirectory().child("mas-work/backup-copy.zip");
                        arc.files.Fi recovery = copy.sibling("recovery.zip");
                        try {
                            try (java.io.InputStream in = store.read(group + "/" + name);
                                 java.io.OutputStream out = copy.write(false)) {
                                Hashing.copy(in, out, SyncManifest.maxPayloadSize);
                            }
                            new ExportManager().createRecoveryCopy(copy, recovery);
                            try (java.io.InputStream in = recovery.read(); java.io.OutputStream out = file.write(false)) {
                                Hashing.copy(in, out, SyncManifest.maxPayloadSize);
                            }
                        } finally { copy.delete(); recovery.delete(); }
                    })).minHeight(48f).row();
                }
            }
            if (!any) body.add("@mas-no-backups").wrap().left().row();
            dialog.cont.pane(body).grow();
            dialog.addCloseButton();
            dialog.show();
        } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("backups", error))); }
    }

    private void openReview(SettingsMenuDialog.SettingsTable table) {
        try {
            if (!Vars.state.isMenu()) {
                ui.showInfo(Core.bundle.get("mas-review-menu"));
                return;
            }
            SyncCoordinator.Review review = coordinator.review();
            BaseDialog dialog = new BaseDialog("@mas-review");
            dialog.setFillParent(false);
            String device = Vars.android ? "Android" : "PC";
            String peer = Vars.android ? "PC" : "Android";
            dialog.cont.pane(body -> {
                body.defaults().width(Math.min(500f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.85f)).pad(5f);
                body.add("@mas-review-summary").wrap().left().row();
                body.add(Core.bundle.format("mas-review-local", device)).color(mindustry.graphics.Pal.accent).left().row();
                addDifferences(body, review.local, review.remote);
                body.add(Core.bundle.format("mas-review-remote", peer)).color(mindustry.graphics.Pal.accent).left().row();
                addDifferences(body, review.remote, review.local);
                body.button("@mas-keep-local", () -> confirmReview(table, dialog, review, Vars.android ? "android" : "pc")).row();
                body.button("@mas-use-remote", () -> confirmReview(table, dialog, review, Vars.android ? "pc" : "android")).row();
            });
            dialog.buttons.button("@cancel", dialog::hide).size(180f, 50f);
            dialog.addCloseListener();
            dialog.show();
        } catch (Throwable error) {
            ui.showInfo(Core.bundle.get(recordFailure("review", error)));
            buildSettings(table);
        }
    }

    private void addDifferences(arc.scene.ui.layout.Table body, CampaignReview campaign, CampaignReview other) {
        arc.struct.Seq<String> saves = campaign.differingSaves(other);
        arc.struct.Seq<String> unlocks = campaign.exclusiveUnlocks(other);
        arc.scene.ui.Label summary = body.add("").wrap().left().get();
        body.row();
        arc.func.Boolc show = all -> {
            int limit = all ? Integer.MAX_VALUE : 5;
            arc.struct.Seq<String> visible = unlocks.copy();
            visible.truncate(limit);
            String names = visible.isEmpty() ? "—" : visible.toString(", ") + (unlocks.size > limit ? " …" : "");
            summary.setText(Core.bundle.format("mas-review-files", campaign.saves, campaign.unlocks,
                    campaign.changedSaves(saves, limit), names));
        };
        show.get(false);
        if (saves.size > 5 || unlocks.size > 5) body.check(Core.bundle.get("mas-review-all"), false, show).row();
    }

    private void confirmReview(SettingsMenuDialog.SettingsTable table, BaseDialog dialog, SyncCoordinator.Review review, String choice) {
        ui.showConfirm(Core.bundle.get("mas-review"), Core.bundle.get("mas-confirm-" + choice), () -> {
            dialog.hide();
            try {
                coordinator.confirm(review, choice);
                setStatus("mas-decision-staged");
                ui.showInfo(Core.bundle.get("mas-decision-staged"));
            } catch (Throwable error) {
                ui.showInfo(Core.bundle.get(recordFailure("decision", error)));
            }
            buildSettings(table);
        });
    }
}

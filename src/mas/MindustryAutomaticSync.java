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
                setStatus("mas-status-up-to-date");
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
        if (value.contains("peer pending")) return "mas-peer-pending";
        if (value.contains("full restart required")) return "mas-status-restart-required";
        if (value.contains("permission") || value.contains("access denied")) return "mas-error-permission";
        if (value.contains("no space") || value.contains("not enough space") || value.contains("disk full")
                || value.contains("space left") || value.contains("enospc")) return "mas-error-space";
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
        table.defaults().size(400f, 60f).left();
        SettingsMenuDialog.SettingsTable.AreaTextSetting syncLocation = new SettingsMenuDialog.SettingsTable.AreaTextSetting(
                "mas-sync-location", "", (s) -> {
        }
        );
        syncLocation.add(table);
        table.button("@mas-choose-location", () -> {
                    FileManager.showDirectoryChooser(Core.bundle.get("mas-choose-sync-folder"), uri -> {
                        Core.settings.put("mas-sync-location", uri);
                        buildSettings(table);
                    });
                })
                .padTop(3f).row();
        SettingsMenuDialog.SettingsTable.AreaTextSetting backupLocation = new SettingsMenuDialog.SettingsTable.AreaTextSetting(
                "mas-backup-location", "", (s) -> {
        }
        );
        backupLocation.add(table);
        table.button("@mas-choose-backup-location", () -> {
                    FileManager.showDirectoryChooser(Core.bundle.get("mas-choose-backup-folder"), uri -> {
                        Core.settings.put("mas-backup-location", uri);
                        buildSettings(table);
                    });
                })
                .padTop(3f).row();
        SettingsMenuDialog.SettingsTable.CheckSetting enableExport = new SettingsMenuDialog.SettingsTable.CheckSetting("mas-enable-export", false, (n) -> {
        });
        enableExport.add(table);
        SettingsMenuDialog.SettingsTable.CheckSetting loadIfChanged = new SettingsMenuDialog.SettingsTable.CheckSetting("mas-enable-import", false, (n) -> {
        });
        loadIfChanged.add(table);
        table.add(Core.bundle.get("mas-status-title")).left().padTop(8f).row();
        String statusKey = Core.settings.getString("mas-status-key", "mas-status-idle");
        table.add(Core.bundle.get(statusKey, Core.bundle.get("mas-status-idle"))).wrap().growX().left().row();
        if ("mas-review-needed".equals(statusKey) || "mas-review-expired".equals(statusKey)) {
            table.button("@mas-review", () -> openReview(table)).growX().row();
        }
        table.button("@mas-retry", () -> {
            retryImport();
            buildSettings(table);
        }).growX().row();
        table.button(
                Core.bundle.get("settings.reset", "Reset to Defaults"),
                () -> {
                    Core.settings.remove("mas-sync-location");
                    Core.settings.remove("mas-backup-location");
                    Core.settings.remove("mas-export-location");
                    Core.settings.remove("mas-enable-export");
                    Core.settings.remove("mas-enable-import");
                    Core.settings.remove("mas-status-key");
                    buildSettings(table);
                }
        ).growX().row();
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
                body.add(Core.bundle.format("mas-review-files", review.local.saves, review.local.unlocks,
                        review.local.changedSaves(review.remote))).wrap().left().row();
                body.add(Core.bundle.format("mas-review-remote", peer)).color(mindustry.graphics.Pal.accent).left().row();
                body.add(Core.bundle.format("mas-review-files", review.remote.saves, review.remote.unlocks,
                        review.remote.changedSaves(review.local))).wrap().left().row();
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

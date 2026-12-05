package mas;

import arc.Core;
import arc.Events;
import arc.util.Log;
import mindustry.Vars;
import mindustry.gen.Icon;
import arc.scene.ui.layout.Table;
import mindustry.core.Version;
import mindustry.game.EventType;
import mindustry.game.Saves.SaveSlot;
import mindustry.io.SaveMeta;
import mindustry.mod.Mod;
import mindustry.ui.dialogs.SettingsMenuDialog;
import mindustry.ui.dialogs.BaseDialog;

import java.io.IOException;

import static mindustry.Vars.ui;

public class MindustryAutomaticSync extends Mod {
    private SyncCoordinator coordinator;
    private boolean exportPending;
    private boolean exportRunning;
    private SaveSlot exitSlot;
    private SaveMeta beforeExit;
    private boolean exitHandled;
    private LocalSectorSave pendingPublication;
    private String deliveryKey = "mas-delivery-pending";
    private boolean checkingDelivery;
    private int deliveryRevision;
    private BaseDialog reviewDialog;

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
                if (coordinator.startupDecision == null) {
                    messageKey = "mas-successful-import";
                    setStatus("mas-status-imported");
                }
            } else {
                setStatus(Core.settings.getBool("mas-enable-import") ? "mas-status-up-to-date" : "mas-status-import-disabled");
            }
        } catch (Throwable e) {
            if ("mas-await-peer".equals(failureKey(e))) setStatus("mas-await-peer");
            else messageKey = recordFailure("import", e);
        }
        SyncCoordinator.DecisionNotice decision = coordinator == null ? null : coordinator.startupDecision;
        if (decision != null && messageKey == null) setStatus("mas-choice-" + decision.phase);
        if (coordinator != null && coordinator.hasReceivedCampaign()) Core.settings.put("mas-first-received", true);

        Events.on(EventType.SaveWriteEvent.class, e -> {
            SaveSlot slot = Vars.control == null ? null : Vars.control.saves.getCurrent();
            if (slot != null && Vars.state.isCampaign() && Vars.state.getSector().save == slot
                    && LocalSectorSave.fromExitDialog()) {
                exitSlot = slot;
                beforeExit = slot.meta;
                return;
            }
            exitHandled = false;
            pendingPublication = null;
            onSave();
        });
        Events.on(EventType.ResetEvent.class, e -> {
            if (Vars.state.isCampaign() && LocalSectorSave.fromExitDialog()) {
                // Reset runs after the synchronous write, even when opening the file failed.
                exitHandled = true;
                exportPending = false;
                pendingPublication = null;
                if ("mas-status-exported".equals(Core.settings.getString("mas-status-key", "")))
                    setStatus("mas-local-save-unconfirmed");
                if (exitSlot != null) finishExitSave(exitSlot, beforeExit);
            }
            exitSlot = null;
            beforeExit = null;
        });
        Events.on(EventType.DisposeEvent.class, e -> {
            if (!exitHandled && exitSlot == null) exportNow();
        });
        Events.on(EventType.ClientLoadEvent.class, e -> {
            if (Vars.android) Core.app.addListener(new ResumeCampaign(coordinator, this::reviewNotice));
            Vars.ui.planet.shown(() -> Core.app.post(() -> {
                if (Vars.state.isMenu() && Vars.ui.planet.isShown()
                        && Vars.ui.planet.mode == mindustry.ui.dialogs.PlanetDialog.Mode.look
                        && Core.settings.getBool("mas-enable-import") && !Core.settings.getString("mas-sync-location", "").isEmpty())
                    new CampaignEntry(coordinator, this::openReview).check();
            }));
            arc.util.Timer.schedule(this::refreshDelivery, 0f, 15f);
            if (decision != null && messageKey == null) {
                String id = decision.generation + "/" + decision.phase;
                if (!id.equals(Core.settings.getString("mas-choice-last-notice", ""))) {
                    showDecision(decision);
                    Core.settings.put("mas-choice-last-notice", id);
                    Core.settings.forceSave();
                }
            } else if (messageKey != null) {
                String text = "mas-successful-import".equals(messageKey)
                        ? Core.bundle.format(messageKey, Vars.android ? "PC" : "Android") : Core.bundle.get(messageKey);
                if (messageDetail != null) text += "\n" + messageDetail;
                if ("mas-review-needed".equals(messageKey)) reviewNotice();
                else Vars.ui.showInfo(text);
            }
        });
    }

    private static String decisionSteps(SyncCoordinator.DecisionNotice decision) {
        return Core.bundle.format("mas-choice-" + decision.phase, Vars.android ? "Android" : "PC", Vars.android ? "PC" : "Android");
    }

    static String statusText(SyncCoordinator coordinator, String key) {
        SyncCoordinator.DecisionNotice notice = coordinator == null ? null : coordinator.startupDecision;
        if (notice != null && (key.equals("mas-choice-" + notice.phase)
                || ("mas-await-peer".equals(key) && "offer".equals(notice.phase))))
            return Core.bundle.get("mas-choice-from-" + notice.source) + "\n" + decisionSteps(notice);
        return Core.bundle.get(key, Core.bundle.get("mas-status-idle"));
    }

    private void showDecision(SyncCoordinator.DecisionNotice decision) {
        BaseDialog dialog = new BaseDialog("@mas-choice-title");
        dialog.cont.background(mindustry.ui.Styles.black);
        dialog.cont.pane(body -> {
            body.defaults().width(Math.min(510f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.84f)).left().pad(6f);
            deviceHeading(body, decision.source, "@mas-choice-from-" + decision.source);
            body.add(decisionSteps(decision)).wrap().row();
        }).grow().get().setScrollingDisabled(true, false);
        dialog.buttons.button("@ok", Icon.okSmall, dialog::hide).minWidth(130f).minHeight(48f);
        dialog.addCloseListener();
        dialog.show();
    }

    private void finishExitSave(SaveSlot slot, SaveMeta before) {
        // A thrown write keeps the old metadata and Mindustry displays its own error.
        if (slot.meta == before) return;
        if (!LocalSectorSave.confirmed(slot.file, before, slot.meta)) {
            ui.showInfo(Core.bundle.get("mas-local-save-unconfirmed"));
            return;
        }
        String result;
        try {
            if (coordinator == null) coordinator = new SyncCoordinator();
            if (Core.settings.getBool("mas-enable-export")) {
                if ("mas-local-save-unconfirmed".equals(Core.settings.getString("mas-status-key", "")))
                    setStatus("mas-local-save-confirmed");
                pendingPublication = new LocalSectorSave(slot.file);
                coordinator.markLocalDirty();
                result = exportNow();
            } else {
                if (!"mas-review-needed".equals(Core.settings.getString("mas-status-key", "")))
                    setStatus("mas-save-export-disabled");
                coordinator.markLocalDirty();
                result = "mas-save-export-disabled";
            }
        } catch (Throwable failure) {
            result = recordFailure("export", failure);
        }
        String outcome = result;
        DeliveryPublication publication = coordinator == null ? null : coordinator.exitPublication;
        Core.app.post(() -> { if (Vars.state.isMenu()) showExitResult(outcome, publication); });
    }

    private void onSave() {
        try {
            if (coordinator != null) coordinator.markLocalDirty();
            queueExport();
        } catch (Throwable failure) {
            recordFailure("save", failure);
        }
    }

    private void queueExport() {
        if (exportPending) return;
        exportPending = true;
        Core.app.post(() -> {
            if (!exportPending) return;
            exportPending = false;
            exportNow();
        });
    }

    private String exportNow() {
        if (coordinator == null || exportRunning) return "mas-invalid-export";
        exportRunning = true;
        deliveryChanged();
        try {
            boolean published = coordinator.exportIfEnabled(pendingPublication) != null;
            if (published) setStatus("mas-status-exported");
            pendingPublication = null;
            if (!Core.settings.getBool("mas-enable-export")) return "mas-save-export-disabled";
            return published ? "mas-exit-published" : "mas-exit-held";
        } catch (Throwable e) {
            return recordFailure("export", e);
        } finally {
            exportRunning = false;
        }
    }

    private void showExitResult(String result) {
        showExitResult(result, coordinator == null ? null : coordinator.exitPublication);
    }

    private void showExitResult(String result, DeliveryPublication publication) {
        if ("mas-exit-published".equals(result) && !Core.settings.getBool("mas-show-pending-exit", true)) {
            refreshDelivery();
            return;
        }
        BaseDialog dialog = new BaseDialog("MinSync");
        dialog.cont.background(mindustry.ui.Styles.black);
        boolean failed = !result.equals("mas-exit-published") && !result.equals("mas-exit-held")
                && !result.equals("mas-save-export-disabled");
        boolean published = "mas-exit-published".equals(result);
        String peer = Vars.android ? "PC" : "Android";
        String message = published ? Core.bundle.format(result, peer)
                : "mas-error-permission".equals(result) ? Core.bundle.get("mas-exit-permission")
                : (failed ? Core.bundle.get("mas-exit-publish-failed") + "\n\n" : "") + Core.bundle.get(result);
        dialog.cont.pane(body -> {
            body.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.8f)).pad(5f);
            if (published) body.add("@mas-local-save-confirmed").color(mindustry.graphics.Pal.heal).left().row();
            arc.scene.ui.Label label = body.add(message).wrap().left().get();
            body.row();
            if ("mas-review-needed".equals(result))
                body.button("@mas-review", Icon.list, () -> { dialog.hide(); openReview(); }).minHeight(48f).row();
            if ("mas-exit-published".equals(result) && publication != null) {
                checkExitIndex(dialog, label, publication);
                boolean[] confirmed = {false};
                label.update(() -> {
                    boolean received = coordinator.exitPublication == publication && "mas-delivery-received".equals(deliveryKey);
                    if (received != confirmed[0]) {
                        label.setText(received ? deliveryText() : message);
                        confirmed[0] = received;
                    }
                });
                if (deliveryConfigured())
                    body.button("@mas-delivery-check", Icon.refresh, this::refreshDelivery).disabled(b -> checkingDelivery).minHeight(48f).row();
                else {
                    body.add(Core.bundle.format("mas-exit-confirm-help", peer)).color(arc.graphics.Color.lightGray).wrap().left().padTop(12f).row();
                    body.button("@mas-delivery", Icon.settings, () -> openDelivery(() -> {
                        dialog.hide();
                        showExitResult(result, publication);
                    })).minHeight(48f).row();
                }
                refreshDelivery();
            }
            if (failed && pendingPublication != null) {
                boolean choose = "mas-error-permission".equals(result) || "mas-error-configuration".equals(result) || "mas-original-folder".equals(result);
                body.button(choose ? "@mas-exit-reconnect" : "@mas-retry-publish", Icon.refresh, () -> {
                    if (choose) {
                        FileManager.showDirectoryChooser(Core.bundle.get("mas-choose-sync-folder"), location -> {
                            dialog.hide();
                            try {
                                coordinator.connect(location);
                                showExitResult(exportNow());
                            } catch (Throwable error) {
                                showExitResult(recordFailure("connect", error));
                            }
                        });
                    } else {
                        dialog.hide();
                        showExitResult(exportNow());
                    }
                }).minHeight(48f).row();
            }
        }).grow();
        dialog.buttons.button("@close", Icon.cancelSmall, dialog::hide).minWidth(130f).minHeight(48f);
        dialog.addCloseListener();
        dialog.show();
        if ("mas-review-needed".equals(result) && autoReview()) openReview(true);
    }

    private void checkExitIndex(BaseDialog dialog, arc.scene.ui.Label label, DeliveryPublication publication) {
        DeliveryConnection selected;
        try { selected = DeliveryConnection.load(); }
        catch (RuntimeException unavailable) { return; }
        if (selected.folder.isEmpty() || selected.receiver.isEmpty()) return;
        arc.util.Threads.daemon(() -> {
            try {
                if (!publication.advertised(selected) || !coordinator.stillPublished(publication)) return;
                Core.app.post(() -> {
                    if (!dialog.isShown() || coordinator.exitPublication != publication) return;
                    try {
                        DeliveryConnection current = DeliveryConnection.load();
                        if (current.sameSelection(selected) && !"mas-delivery-received".equals(deliveryKey)) {
                            label.setText(Core.bundle.get("mas-delivery-advertised"));
                        }
                    } catch (RuntimeException unavailable) { /* Keep delivery unconfirmed. */ }
                });
            } catch (IOException | RuntimeException unavailable) { /* A missing or stale index is expected. */ }
        });
    }

    private void deliveryChanged() {
        deliveryRevision++;
        deliveryKey = "mas-delivery-pending";
    }

    private boolean deliveryConfigured() {
        try { return !DeliveryConnection.load().receiver.isEmpty(); }
        catch (RuntimeException unavailable) { return false; }
    }

    private void openDelivery(Runnable refresh) {
        DeliverySettings settings = new DeliverySettings();
        settings.hidden(() -> { deliveryChanged(); refreshDelivery(); refresh.run(); });
        settings.show();
    }

    private String deliveryText() {
        if (coordinator != null && !coordinator.hasPublishedCampaign()) return Core.bundle.get("mas-delivery-no-publication");
        return Core.bundle.format(deliveryKey, Vars.android ? "PC" : "Android");
    }

    private void refreshDelivery() {
        if (checkingDelivery || coordinator == null || (!Vars.state.isMenu() && !Core.settings.getBool("mas-notify-received", false))
                || Core.settings.getString("mas-sync-location", "").isEmpty()) return;
        checkingDelivery = true;
        int revision = deliveryRevision;
        arc.util.Threads.daemon(() -> {
            SyncCoordinator.Confirmation receipt = null;
            DeliveryConnection selected = null;
            try {
                selected = DeliveryConnection.load();
                if (!selected.folder.isEmpty() && !selected.receiver.isEmpty()) {
                    String self = selected.selectedLocalDevice();
                    if (selected.sameSelection(DeliveryConnection.load())) receipt = coordinator.checkDelivery(selected, self);
                }
            } catch (IOException | RuntimeException unavailable) { /* Recheck from the menu. */ }
            SyncCoordinator.Confirmation result = receipt;
            DeliveryConnection checked = selected;
            Core.app.post(() -> {
                checkingDelivery = false;
                if (revision != deliveryRevision) { refreshDelivery(); return; }
                deliveryKey = "mas-delivery-pending";
                if (result == null) return;
                try {
                    if (!checked.sameSelection(DeliveryConnection.load())) return;
                } catch (RuntimeException unavailable) { return; }
                deliveryKey = "mas-delivery-received";
                String key = "mas-delivery-seen-" + result.devicePair;
                if (result.publication.generationId.equals(Core.settings.getString(key, ""))) return;
                Core.settings.put(key, result.publication.generationId);
                Core.settings.forceSave();
                if (Core.settings.getBool("mas-notify-received", false))
                    ui.showInfoFade(Core.bundle.format("mas-received-toast", Vars.android ? "PC" : "Android",
                            Long.toString(result.publication.producerSequence)), 4f);
            });
        });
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
        if (value.contains("folder identity") || value.contains("restore the original folder") || value.contains("sync root marker missing"))
            return "mas-original-folder";
        if (value.contains("sync and backup folders must not overlap") || value.contains("backup folder is shared by syncthing"))
            return "mas-backup-outside-sync";
        if (value.contains("backup") && !value.contains("checksum")) return "mas-error-backup";
        if (value.contains("syncthing conflict detected")) return "mas-error-file-conflict";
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
            if ("mas-review-needed".equals(key)) reviewNotice();
            else ui.showInfo(statusText(coordinator, key));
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
        table.background(mindustry.ui.Styles.black);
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
            if (linked) {
                folderReceipt(panel, Core.settings.getString("mas-sync-location"));
                panel.add(Core.settings.getBool("mas-first-received", false) ? "@mas-first-received" : "@mas-first-waiting").wrap().row();
            }
            panel.add(showStatus ? "@mas-status-title" : "@mas-setup").color(mindustry.graphics.Pal.accent).padTop(6f).row();
            panel.add(showStatus ? statusText(coordinator, statusKey) : Core.bundle.get("mas-setup-help"))
                    .wrap().color(arc.graphics.Color.lightGray).padTop(6f).row();
        }).row();
        if (!linked) {
            table.button("@mas-guide", Icon.bookOpen, () -> new SetupGuide(() -> chooseShared(table)).show()).minHeight(52f).row();
            table.button("@mas-connect", mindustry.gen.Icon.folder, () -> chooseShared(table)).minHeight(52f).row();
            table.button("@mas-backups", mindustry.gen.Icon.download, this::showBackups).minHeight(48f).row();
            return;
        }
        if (coordinator != null && coordinator.canReconsider()
                && ("mas-error-decision-backup".equals(statusKey) || "mas-review-expired".equals(statusKey))) {
            table.button("@mas-reconsider", Icon.list, () -> {
                if (!Vars.state.isMenu()) { ui.showInfo(Core.bundle.get("mas-review-menu")); return; }
                ui.showConfirm(Core.bundle.get("mas-reconsider"), Core.bundle.get("mas-reconsider-confirm"), () -> {
                    try {
                        coordinator.reconsider();
                        setStatus("mas-review-needed");
                        openReview();
                    } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("review", error))); }
                    buildSettings(table);
                });
            }).minHeight(48f).row();
        } else if ("mas-review-needed".equals(statusKey) || "mas-review-expired".equals(statusKey)) {
            table.button("@mas-review", Icon.list, this::openReview).minHeight(48f).row();
        }
        if (pendingPublication != null) {
            table.button("@mas-retry-publish", Icon.refresh, () -> { showExitResult(exportNow()); buildSettings(table); }).minHeight(48f).row();
        }
        table.button("@mas-guide", Icon.bookOpen,
                () -> new SetupGuide(() -> chooseShared(table)).show()).minHeight(48f).row();
        table.label(this::deliveryText).color(arc.graphics.Color.lightGray).wrap().left().padTop(10f).row();
        if (deliveryConfigured())
            table.button("@mas-delivery-check", Icon.refresh, this::refreshDelivery).disabled(b -> checkingDelivery || !Vars.state.isMenu()).minHeight(48f).row();
        table.button("@mas-retry", Icon.refresh, () -> {
            retryImport();
            buildSettings(table);
        }).minHeight(48f).row();
        table.button("@mas-backups", mindustry.gen.Icon.download, this::showBackups).minHeight(48f).row();
        table.button("@mas-options", mindustry.gen.Icon.settings, () -> options(table)).minHeight(48f).row();
        table.button("@mas-delivery", Icon.settings, () -> openDelivery(() -> buildSettings(table))).minHeight(48f).row();
    }

    static void folderReceipt(arc.scene.ui.layout.Table parent, String location) {
        String caption = Vars.android ? AndroidTreeSyncStore.folderCaption(location) : location;
        parent.table(mindustry.gen.Tex.paneSolid, card -> {
            card.margin(8f);
            card.image(mindustry.gen.Icon.ok).color(mindustry.graphics.Pal.heal).size(26f).padRight(10f);
            card.table(text -> {
                text.left();
                text.add("@mas-folder-linked").color(mindustry.graphics.Pal.heal).left().row();
                text.add(caption.replace("[", "[[")).wrap().growX().left();
            }).growX();
        }).growX().padBottom(6f).row();
    }

    private void chooseShared(SettingsMenuDialog.SettingsTable table) {
        FileManager.showDirectoryChooser(Core.bundle.get("mas-choose-sync-folder"), location -> {
            try {
                if (coordinator == null) coordinator = new SyncCoordinator();
                coordinator.connect(location);
                if (!Core.settings.getBool("mas-enable-import")) setStatus("mas-status-import-disabled");
                else setStatus(coordinator.validatePendingImport() ? "mas-status-ready-restart" : "mas-linked");
            } catch (Throwable error) {
                String key = recordFailure("connect", error);
                if ("mas-review-needed".equals(key)) reviewNotice();
                else ui.showInfo(statusText(coordinator, key));
            }
            buildSettings(table);
        });
    }

    private void options(SettingsMenuDialog.SettingsTable table) {
        BaseDialog dialog = new BaseDialog("@mas-options");
        dialog.cont.background(mindustry.ui.Styles.black);
        dialog.cont.pane(body -> {
            body.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.87f)).pad(5f).left();
            body.add("@mas-options-transfers").color(mindustry.graphics.Pal.accent).row();
            for (String key : new String[]{"mas-enable-import", "mas-enable-export"}) {
                wrappedCheck(body, "setting." + key + ".name", Core.settings.getBool(key), enabled -> {
                    Core.settings.put(key, enabled);
                    if (key.equals("mas-enable-import") && !Core.settings.getString("mas-status-key", "").startsWith("mas-review-"))
                        setStatus(enabled ? "mas-status-restart-required" : "mas-status-import-disabled");
                    buildSettings(table);
                });
            }
            body.add("@mas-options-notices").color(mindustry.graphics.Pal.accent).padTop(14f).row();
            preference(body, "mas-show-pending-exit", true);
            preference(body, "mas-notify-received", false);
            preference(body, "mas-auto-review", true);
            preference(body, "mas-review-expanded", false);
            body.add("@mas-options-folders").color(mindustry.graphics.Pal.accent).padTop(14f).row();
            optionRow(body, "mas-choose-sync-folder").button("@mas-choose-sync-folder", Icon.folder, () -> { dialog.hide(); chooseShared(table); });
            optionRow(body, "mas-choose-backup-location").button("@mas-choose-backup-location", Icon.folder, () -> FileManager.showDirectoryChooser(
                    Core.bundle.get("mas-choose-backup-folder"), location -> {
                try {
                    if (coordinator == null) coordinator = new SyncCoordinator();
                    coordinator.chooseBackup(location);
                    dialog.hide();
                } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("backup folder", error))); }
            })).row();
            if (!Core.settings.getString("mas-backup-location", "").isEmpty()) {
                optionRow(body, "mas-default-backups").button("@mas-default-backups", Icon.refresh, () -> {
                    try {
                        if (coordinator == null) coordinator = new SyncCoordinator();
                        coordinator.chooseBackup("");
                        dialog.hide();
                    } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("backup folder", error))); }
                }).row();
            }
        }).grow().get().setScrollingDisabled(true, false);
        dialog.addCloseButton();
        dialog.show();
    }

    private void preference(arc.scene.ui.layout.Table body, String key, boolean fallback) {
        wrappedCheck(body, key, Core.settings.getBool(key, fallback), enabled -> Core.settings.put(key, enabled));
    }

    private void wrappedCheck(arc.scene.ui.layout.Table body, String key, boolean checked, arc.func.Boolc changed) {
        arc.scene.ui.CheckBox check = optionRow(body, key).check(Core.bundle.get(key), checked, changed).minHeight(44f).get();
        check.getLabelCell().growX();
        check.getLabel().setWrap(true);
    }

    private Table optionRow(Table body, String key) {
        String help = Core.bundle.get(key + ".help");
        Table row = body.table().get();
        float width = Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.87f);
        Table control = row.table().width(width - 52f).get();
        control.defaults().width(width - 52f);
        if (!Vars.mobile) control.addListener(new arc.scene.ui.Tooltip(t -> {
            t.background(mindustry.gen.Tex.paneSolid).margin(8f);
            t.add(help).width(295f).wrap();
        }));
        row.button(Icon.infoCircleSmall, mindustry.ui.Styles.clearNonei, () -> ui.showInfo(help)).size(44f);
        body.row();
        return control;
    }

    private void showBackups() {
        try {
            SyncStore store = SyncCoordinator.configuredBackups(SyncStores::open);
            BaseDialog dialog = new BaseDialog("@mas-backups");
            dialog.cont.background(mindustry.ui.Styles.black);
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
                    String exportName;
                    if (group.equals("AutoSync") && SyncCoordinator.completedBackup(name, names)) {
                        long time = Long.parseLong(name.substring(11, 24));
                        label = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, Core.bundle.getLocale()).format(new java.util.Date(time));
                        exportName = name.substring(0, 24);
                    } else if (group.equals("Conflicts") && name.matches("[0-9]{19}-[0-9a-f-]{36}-(pc|android)\\.zip")) {
                        String recordName = name.substring(0, 57) + "record.json";
                        if (!names.contains(recordName)) continue;
                        String role = name.endsWith("pc.zip") ? "pc" : "android";
                        long sequence = Long.parseLong(name.substring(0, 19));
                        label = "#" + sequence + " - " + (role.equals("pc") ? "PC" : "Android");
                        try {
                            String decision = SyncManifest.fromJson(store.readString(group + "/" + recordName)).decision;
                            if (decision != null && decision.matches("(offer|accept)-(pc|android)"))
                                label += " - " + Core.bundle.get(decision.endsWith("-" + role) ? "mas-backup-chosen" : "mas-backup-alternative");
                        } catch (IOException | IllegalArgumentException unreadable) { /* The archive can still be recovered. */ }
                        exportName = "campaign-" + sequence + "-" + role + "-" + name.substring(20, 28);
                    } else continue;
                    if (!heading) {
                        body.add(group.equals("AutoSync") ? Core.bundle.format("mas-before-import-device", Vars.android ? "Android" : "PC") : Core.bundle.get("mas-compared"))
                                .color(mindustry.graphics.Pal.accent).left().row();
                        heading = true;
                    }
                    any = true;
                    body.button(Core.bundle.format("mas-export-backup", label), mindustry.gen.Icon.download, () -> mindustry.ui.FileChooser.export("MinSync-" + exportName, "zip", file -> {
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
            if (any) body.add("@mas-restore-help").wrap().left().row();
            else body.add("@mas-no-backups").wrap().left().row();
            dialog.cont.pane(body).grow();
            dialog.addCloseButton();
            dialog.show();
        } catch (Throwable error) { ui.showInfo(Core.bundle.get(recordFailure("backups", error))); }
    }

    static boolean autoReview() {
        return Vars.state.isMenu() && Core.settings.getBool("mas-auto-review", true);
    }

    private void reviewNotice() {
        if (autoReview()) { openReview(); return; }
        BaseDialog notice = new BaseDialog("MinSync");
        notice.cont.background(mindustry.ui.Styles.black);
        notice.cont.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.8f)).pad(5f);
        notice.cont.add("@mas-review-needed").wrap().left().row();
        notice.cont.button("@mas-review", Icon.list, () -> { notice.hide(); openReview(); }).minHeight(48f).row();
        notice.cont.button("@mas-review-later", Icon.leftSmall, notice::hide).minHeight(48f);
        notice.addCloseListener();
        notice.show();
    }

    private void openReview() {
        openReview(false);
    }

    private void openReview(boolean afterSave) {
        if (reviewDialog != null && reviewDialog.isShown()) return;
        try {
            if (!Vars.state.isMenu()) {
                ui.showInfo(Core.bundle.get("mas-review-menu"));
                return;
            }
            SyncCoordinator.Review review = coordinator.review();
            BaseDialog dialog = new BaseDialog("@mas-review");
            dialog.cont.background(mindustry.ui.Styles.black);
            boolean android = Vars.android;
            dialog.cont.pane(body -> {
                float width = Math.min(690f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.84f);
                body.top();
                body.defaults().width(width).pad(4f);
                if (afterSave) body.add("@mas-exit-publish-failed").wrap().left().row();
                body.add("@mas-review-summary").wrap().left().row();
                CampaignReview pc = android ? review.remote : review.local;
                CampaignReview phone = android ? review.local : review.remote;
                Table grid = body.table().get();
                body.row();
                addDifferences(body, grid, width, pc, phone);
            }).grow().get().setScrollingDisabled(true, false);
            dialog.buttons.table(choices -> {
                float width = Math.min(260f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.43f);
                for (String role : new String[]{"pc", "android"})
                    choices.button("@mas-keep-" + role, Core.atlas.<arc.scene.style.Drawable>getDrawable("mas-guide-" + role),
                            () -> confirmReview(dialog, review, role)).width(width).minHeight(48f).wrapLabel(true).pad(2f);
            }).row();
            dialog.buttons.button("@mas-review-later", Icon.leftSmall, dialog::hide).minWidth(180f).minHeight(50f);
            dialog.addCloseListener();
            reviewDialog = dialog;
            dialog.hidden(() -> { if (reviewDialog == dialog) reviewDialog = null; });
            dialog.show();
        } catch (Throwable error) {
            ui.showInfo(Core.bundle.get(recordFailure("review", error)));
        }
    }

    static void deviceHeading(arc.scene.ui.layout.Table body, String role, String label) {
        body.table(header -> {
            header.left();
            header.image(Core.atlas.find("mas-guide-" + role)).size(22f).padRight(7f);
            header.add(label).color(mindustry.graphics.Pal.accent);
        }).padTop(10f).row();
    }

    private void addDifferences(Table body, Table grid, float width, CampaignReview pc, CampaignReview phone) {
        var pcSaves = pc.differingSaves(phone);
        var phoneSaves = phone.differingSaves(pc);
        var pcUnlocks = pc.exclusiveUnlocks(phone);
        var phoneUnlocks = phone.exclusiveUnlocks(pc);
        arc.func.Boolc show = all -> {
            grid.clearChildren();
            grid.defaults().width(width / 2f - 10f).top().left().pad(4f);
            for (String role : new String[]{"pc", "android"})
                grid.table(cell -> deviceHeading(cell, role, "@mas-campaign-" + role));
            grid.row();
            int limit = all ? Integer.MAX_VALUE : 5;
            comparisonRow(grid, "mas-review-counts", Core.bundle.format("mas-review-totals", pc.saves, pc.unlocks),
                    Core.bundle.format("mas-review-totals", phone.saves, phone.unlocks));
            comparisonRow(grid, "mas-review-different", pc.changedSaves(pcSaves, limit), phone.changedSaves(phoneSaves, limit));
            comparisonRow(grid, "mas-review-exclusive", unlockList(pcUnlocks, limit), unlockList(phoneUnlocks, limit));
        };
        boolean expanded = Core.settings.getBool("mas-review-expanded", false);
        show.get(expanded);
        if (Math.max(Math.max(pcSaves.size, phoneSaves.size), Math.max(pcUnlocks.size, phoneUnlocks.size)) > 5)
            body.check(Core.bundle.get("mas-review-all"), expanded, show).minHeight(44f).left().row();
    }

    private void comparisonRow(Table grid, String key, String pc, String phone) {
        grid.table(mindustry.ui.Styles.grayPanel, band -> band.add("@" + key).left().growX())
                .colspan(2).width(0f).growX().row();
        grid.add(pc).wrap();
        grid.add(phone).wrap().row();
    }

    private String unlockList(arc.struct.Seq<String> unlocks, int limit) {
        var visible = unlocks.copy();
        visible.truncate(limit);
        return visible.isEmpty() ? "-" : visible.toString("\n") + (unlocks.size > limit ? "\n..." : "");
    }

    private void confirmReview(BaseDialog dialog, SyncCoordinator.Review review, String choice) {
        ui.showConfirm(Core.bundle.get("mas-review"), Core.bundle.get("mas-confirm-" + choice), () -> {
            dialog.hide();
            try {
                coordinator.confirm(review, choice);
                setStatus("mas-decision-staged");
                ui.showInfo(Core.bundle.get("mas-choice-from-" + choice) + "\n\n" + Core.bundle.get("mas-decision-staged"));
            } catch (Throwable error) {
                ui.showInfo(Core.bundle.get(recordFailure("decision", error)));
            }
        });
    }
}

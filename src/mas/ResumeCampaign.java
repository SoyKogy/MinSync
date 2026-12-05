package mas;

import arc.ApplicationListener;
import arc.Core;
import arc.util.Threads;
import mindustry.Vars;
import mindustry.game.Saves.SaveSlot;
import mindustry.io.SaveMeta;
import mindustry.ui.dialogs.BaseDialog;

import java.io.IOException;

/** A warm Android activity can inspect a delivery while keeping its live sector in memory. */
final class ResumeCampaign implements ApplicationListener {
    private final SyncCoordinator coordinator;
    private final Runnable reviewNotice;
    private boolean backgrounded;
    private int resumeCheck;
    private BaseDialog dialog;

    ResumeCampaign(SyncCoordinator coordinator, Runnable reviewNotice) {
        this.coordinator = coordinator;
        this.reviewNotice = reviewNotice;
    }

    @Override public void pause() {
        backgrounded = true;
        resumeCheck++;
    }

    @Override public void resume() {
        if (!backgrounded) return;
        backgrounded = false;
        if (coordinator == null || !Core.settings.getBool("mas-enable-import") || Vars.net.active()
                || Core.settings.getString("mas-sync-location", "").isEmpty()
                || !(Vars.state.isMenu() || Vars.state.isCampaign())) return;
        try {
            if (!coordinator.campaignNeedsCheck()) {
                if (dialog != null && dialog.isShown()) dialog.hide();
                return;
            }
        } catch (IOException | RuntimeException error) {
            show(MindustryAutomaticSync.failureKey(error));
            return;
        }
        show("mas-entry-checking");
        BaseDialog current = dialog;
        int check = resumeCheck;
        Threads.daemon(() -> {
            String key;
            try { key = coordinator.validatePendingImport() ? "mas-status-ready-restart" : null; }
            catch (IOException | RuntimeException error) { key = MindustryAutomaticSync.failureKey(error); }
            String result = key;
            Core.app.post(() -> {
                if (check != resumeCheck || dialog != current || !current.isShown()) return;
                if (result == null) current.hide();
                else if ("mas-review-needed".equals(result) && Vars.state.isMenu()) {
                    current.hide();
                    Core.settings.put("mas-status-key", result);
                    reviewNotice.run();
                } else show(result);
            });
        });
    }

    private void show(String key) {
        boolean first = dialog == null || !dialog.isShown();
        if (first) {
            dialog = new BaseDialog("MinSync") {{ shouldPause = true; }};
        }
        dialog.cont.clearChildren();
        dialog.cont.pane(body -> {
            body.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.8f)).pad(5f);
            body.add(MindustryAutomaticSync.statusText(coordinator, key)).wrap().left().row();
            if ("mas-entry-checking".equals(key)) return;
            body.add("@mas-entry-local-risk").wrap().left().row();
            boolean active = Vars.state.isCampaign() && Vars.state.isGame();
            if (active && !Vars.disableSave && !Vars.state.gameOver && Vars.control.saves.getCurrent() != null) {
                body.button("mas-status-ready-restart".equals(key) ? "@mas-resume-save-restart" : "@mas-resume-save-menu", mindustry.gen.Icon.save,
                        () -> saveAndReturn(key)).minHeight(48f).row();
            } else if (!active && "mas-status-ready-restart".equals(key)) {
                body.button("@mas-resume-restart", mindustry.gen.Icon.infoSmall, () -> { dialog.hide(); Vars.ui.showInfo("@mas-resume-reopen"); }).minHeight(48f).row();
            }
            body.button("@mas-entry-continue", mindustry.gen.Icon.play, dialog::hide).minHeight(48f).row();
        }).grow();
        if (first) dialog.show();
    }

    private void saveAndReturn(String key) {
        SaveSlot slot = Vars.control.saves.getCurrent();
        if (slot == null || !Vars.state.isCampaign() || Vars.state.getSector().save != slot || Vars.disableSave) return;
        SaveMeta before = slot.meta;
        try {
            slot.save();
            if (!LocalSectorSave.confirmed(slot.file, before, slot.meta)) throw new IOException("Unconfirmed sector save.");
        } catch (IOException | RuntimeException error) {
            Vars.ui.showInfo("@mas-local-save-unconfirmed");
            return;
        }
        dialog.hide();
        if ("mas-review-needed".equals(key)) Core.settings.put("mas-status-key", key);
        Vars.logic.reset();
        Core.app.post(() -> {
            if ("mas-review-needed".equals(key)) reviewNotice.run();
            else Vars.ui.showInfo("@mas-resume-reopen");
        });
    }
}

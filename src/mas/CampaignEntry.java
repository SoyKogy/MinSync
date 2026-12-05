package mas;

import arc.Core;
import arc.util.Threads;
import mindustry.Vars;
import mindustry.ui.dialogs.BaseDialog;

import java.io.IOException;

final class CampaignEntry {
    private final SyncCoordinator coordinator;
    private final Runnable openReview;
    private BaseDialog dialog;
    private Runnable leave;

    CampaignEntry(SyncCoordinator coordinator, Runnable openReview) {
        this.coordinator = coordinator;
        this.openReview = openReview;
    }

    void check() {
        if (coordinator == null) {
            show(Core.settings.getString("mas-status-key", "mas-error-local-state"));
            return;
        }
        try {
            if (!coordinator.campaignNeedsCheck()) {
                if (dialog != null) dialog.hide();
                return;
            }
        } catch (IOException | RuntimeException error) {
            show(MindustryAutomaticSync.failureKey(error));
            return;
        }
        show("mas-entry-checking");
        Threads.daemon(() -> {
            String key;
            try { key = coordinator.validatePendingImport() ? "mas-status-ready-restart" : null; }
            catch (IOException | RuntimeException error) { key = MindustryAutomaticSync.failureKey(error); }
            String result = key;
            Core.app.post(() -> {
                if (!dialog.isShown() || !Vars.ui.planet.isShown() || !Vars.state.isMenu()) return;
                if (result == null) dialog.hide();
                else {
                    show(result);
                    if ("mas-review-needed".equals(result) && MindustryAutomaticSync.autoReview()) {
                        Core.settings.put("mas-status-key", result);
                        dialog.update(() -> {
                            if ("mas-decision-staged".equals(Core.settings.getString("mas-status-key", ""))) {
                                dialog.hide();
                                leave.run();
                            }
                        });
                        openReview.run();
                    }
                }
            });
        });
    }

    private void show(String key) {
        boolean first = dialog == null;
        if (first) {
            dialog = new BaseDialog("MinSync");
            arc.scene.ui.Dialog underneath = Core.scene.getDialog();
            leave = () -> {
                if (underneath != null && underneath != Vars.ui.planet
                        && underneath.title.getText().toString().equals(Core.bundle.get("campaign.select"))) underneath.hide();
                Vars.ui.planet.hide();
            };
            dialog.closeOnBack(leave);
            dialog.buttons.button("@back", mindustry.gen.Icon.leftSmall, () -> { dialog.hide(); leave.run(); }).minWidth(130f).minHeight(48f);
        }
        dialog.cont.clearChildren();
        dialog.cont.pane(body -> {
            body.defaults().width(Math.min(420f, Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() * 0.8f)).pad(5f);
            body.add(MindustryAutomaticSync.statusText(coordinator, key)).wrap().left().row();
            if ("mas-entry-checking".equals(key)) return;
            String prior = Core.settings.getString("mas-status-key", "");
            if ("mas-status-ready-restart".equals(key) && ("mas-error-backup".equals(prior) || "mas-error-space".equals(prior)))
                body.add("@" + prior).wrap().left().row();
            body.add("@mas-entry-local-risk").wrap().left().row();
            if ("mas-review-needed".equals(key)) body.button("@mas-review", mindustry.gen.Icon.list, () -> {
                Core.settings.put("mas-status-key", key);
                dialog.hide();
                leave.run();
                openReview.run();
            }).minHeight(48f).row();
            body.button("@mas-retry", mindustry.gen.Icon.refresh, this::check).minHeight(48f).row();
            body.button("@mas-entry-continue", mindustry.gen.Icon.play, dialog::hide).minHeight(48f).row();
        }).grow();
        if (first) dialog.show();
    }
}

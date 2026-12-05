package mas;

import arc.Core;
import arc.scene.ui.Label;
import arc.scene.ui.ScrollPane;
import arc.scene.ui.layout.Cell;
import arc.scene.ui.layout.Scl;
import arc.scene.ui.layout.Table;
import mindustry.Vars;
import mindustry.gen.Icon;
import arc.scene.style.Drawable;
import mindustry.ui.dialogs.BaseDialog;

final class SetupGuide extends BaseDialog {
    private static final String[] pages = {"install", "pair", "folder", "link", "send", "receive"};
    // Keep the existing saved checkpoints, including positions inside the former steps.
    private static final int[] checkpoints = {0, 2, 5, 7, 8, 10};
    private static final int link = 3;
    private static final String androidDownload = "https://github.com/researchxxl/syncthing-android/releases/latest";
    private static final String windowsDownload = "https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest";
    private final Table body = new Table();
    private final Table receipt = new Table();
    private String shownLocation = "";
    private final Cell<Label> heading;
    private final ScrollPane instructions;
    private final Runnable chooseFolder;
    private int step;
    private int item;

    SetupGuide(Runnable chooseFolder) {
        super("@mas-guide");
        this.chooseFolder = chooseFolder;
        cont.background(mindustry.ui.Styles.black);
        heading = cont.label(() -> (step + 1) + "/" + pages.length + " - " + Core.bundle.get("mas-guide-stage-" + pages[step]))
                .color(mindustry.graphics.Pal.accent).wrap().pad(5f);
        cont.row();
        receipt.update(this::updateReceipt);
        instructions = cont.pane(body).grow().get();
        instructions.setScrollingDisabled(true, false);
        addCloseListener();
        int saved = Core.settings.getInt("mas-guide-step", 0);
        int initial = 0;
        while (initial + 1 < checkpoints.length && checkpoints[initial + 1] <= saved) initial++;
        page(linked() ? initial : Math.min(initial, link));
        resized(this::render);
    }

    private boolean linked() {
        return !Core.settings.getString("mas-sync-location", "").isEmpty();
    }

    private void page(int next) {
        step = next;
        buttons.clearChildren();
        buttons.button("@back", Icon.leftSmall, () -> page(step - 1)).disabled(b -> step == 0).minHeight(48f);
        if (step == pages.length - 1) {
            buttons.button("@mas-guide-done", Icon.okSmall, () -> {
                Core.settings.remove("mas-guide-step");
                Core.settings.forceSave();
                hide();
            }).minHeight(48f);
        } else {
            buttons.button("@mas-guide-next", Icon.rightSmall, () -> page(step + 1))
                    .disabled(b -> step == link && !linked()).minHeight(48f);
            buttons.button("@close", Icon.cancelSmall, this::hide).minHeight(48f);
        }
        Core.settings.put("mas-guide-step", checkpoints[step]);
        Core.settings.forceSave();
        render();
        updateReceipt();
        instructions.setScrollY(0);
        instructions.updateVisualScroll();
    }

    private void updateReceipt() {
        String location = step == link ? Core.settings.getString("mas-sync-location", "") : "";
        if (shownLocation.equals(location)) return;
        shownLocation = location;
        receipt.clearChildren();
        if (!location.isEmpty()) MindustryAutomaticSync.folderReceipt(receipt, location);
    }

    private void open(String url) {
        if (!Core.app.openURI(url)) Vars.ui.showInfo(url);
    }

    private void openGui() {
        try {
            open(DeliveryConnection.load().guiAddress().toString());
        } catch (java.io.IOException | RuntimeException invalid) {
            Vars.ui.showInfo("@mas-delivery-endpoint");
        }
    }

    private void openSyncthing() {
        if (!Vars.android) { openGui(); return; }
        if (AndroidTreeSyncStore.openSyncthingFork()) return;
        BaseDialog options = new BaseDialog("Syncthing");
        options.cont.add("@mas-guide-app-missing").width(Math.min(400f, Core.graphics.getWidth() / Scl.scl() * 0.8f)).wrap().row();
        options.cont.button("@mas-guide-download-android", Icon.download, () -> open(androidDownload)).growX().minHeight(48f).row();
        options.cont.button("@mas-guide-web", Icon.link, this::openGui).growX().minHeight(48f);
        options.addCloseButton();
        options.show();
    }

    private void openCampaign() {
        hide();
        Vars.ui.settings.hide();
        if (Vars.state.isMenu()) Vars.ui.planet.show();
        else Vars.ui.paused.show();
    }

    private void render() {
        body.clearChildren();
        body.top();
        float width = Math.min(680f, Core.graphics.getWidth() / Scl.scl() * 0.82f);
        heading.width(width);
        body.defaults().width(width).pad(4f);
        if (step == link) body.add(receipt).pad(0f).row();
        item = 0;
        String name = pages[step];
        String platform = Vars.android ? "android" : "pc";
        if (name.equals("install")) {
            body.add("@mas-guide-intro").wrap().left().row();
            Label reference = body.add("@mas-guide-repo").color(arc.graphics.Color.sky).wrap().left().get();
            reference.clicked(() -> open("https://github.com/SoyKogy/MinSync/blob/main/" +
                    ("es".equals(Core.bundle.getLocale().getLanguage()) ? "README.es.md#configuración-inicial" : "README.md#set-it-up-once")));
            body.row();
        } else if (name.equals("send") || name.equals("receive")) {
            body.add("@mas-guide-" + name + "-where").color(mindustry.graphics.Pal.accent).wrap().left().row();
            actions(name + "-actions");
            if (name.equals("send"))
                guideButton(Vars.state.isMenu() ? "map" : "pause", Vars.state.isMenu() ? Icon.map : Icon.pause, this::openCampaign);
            return;
        }
        for (String device : new String[]{"pc", "android"}) {
            section(device, name + "-" + device);
            if (!platform.equals(device)) continue;
            switch (name) {
                case "install" -> guideButton("download-" + device, Icon.download, () -> open(Vars.android ? androidDownload : windowsDownload));
                case "pair", "folder" -> guideButton("open-" + device, Icon.link, this::openSyncthing);
                case "link" -> guideButton("choose", Icon.folder, chooseFolder);
            }
        }
        switch (name) {
            case "pair" -> section("pc", "pair-finish");
            case "link" -> {
                body.add("@mas-guide-both").color(mindustry.graphics.Pal.accent).left().padTop(10f).row();
                actions("link-check");
            }
        }
    }

    private void section(String platform, String key) {
        MindustryAutomaticSync.deviceHeading(body, platform, "@mas-guide-" + platform);
        actions(key);
    }

    private void actions(String key) {
        for (String line : Core.bundle.get("mas-guide-" + key).split("\n")) {
            String number = (step + 1) + "." + (++item);
            body.table(row -> {
                row.add(number).color(arc.graphics.Color.lightGray).minWidth(36f).top().left().padRight(6f);
                row.add(line).wrap().growX().left();
            }).row();
        }
    }

    private void guideButton(String key, Drawable icon, Runnable action) {
        body.button("@mas-guide-" + key, icon, action).minHeight(48f).row();
    }
}

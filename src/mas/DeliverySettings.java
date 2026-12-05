package mas;

import arc.Core;
import arc.scene.ui.TextField;
import arc.scene.ui.layout.Scl;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Threads;
import mindustry.Vars;
import mindustry.ui.dialogs.BaseDialog;

final class DeliverySettings extends BaseDialog {
    private final Table body = new Table();
    private int request;

    DeliverySettings() {
        super("@mas-delivery");
        cont.background(mindustry.ui.Styles.black);
        cont.pane(body).grow();
        body.defaults().width(Math.min(430f, Core.graphics.getWidth() / Scl.scl() * 0.82f)).pad(4f);
        buttons.button("@close", mindustry.gen.Icon.cancelSmall, this::hide).minWidth(130f).minHeight(48f);
        addCloseListener();
        hidden(() -> request++);
        form();
    }

    private void form() {
        form(null);
    }

    private void form(DeliveryConnection draft) {
        body.clearChildren();
        DeliveryConnection saved;
        try {
            saved = DeliveryConnection.load();
        } catch (RuntimeException invalid) {
            body.add("@mas-delivery-storage").wrap().row();
            disconnectButton();
            return;
        }
        if (!saved.receiver.isEmpty()) {
            body.add(Core.bundle.format("mas-delivery-selected", caption(saved.folderLabel, saved.folder),
                    caption(saved.receiverLabel, shortId(saved.receiver)))).wrap().left().row();
            body.check(Core.bundle.get("mas-notify-received"), Core.settings.getBool("mas-notify-received", false),
                    enabled -> Core.settings.put("mas-notify-received", enabled)).wrapLabel(true).minHeight(44f).row();
            disconnectButton();
        }
        DeliveryConnection fields = draft == null ? saved : draft;
        body.add("@mas-delivery-help").color(arc.graphics.Color.lightGray).wrap().left().padBottom(10f).row();
        body.add("@mas-delivery-url").wrap().left().row();
        TextField address = new TextField(fields.endpoint);
        body.add(address).row();
        body.button("@mas-guide-web", mindustry.gen.Icon.link, () -> {
            DeliveryConnection local = new DeliveryConnection();
            local.endpoint = address.getText();
            try {
                String url = local.guiAddress().toString();
                if (!Core.app.openURI(url)) Vars.ui.showInfo(url);
            } catch (java.io.IOException invalid) { Vars.ui.showInfo("@mas-delivery-endpoint"); }
        }).minHeight(44f).row();
        body.add("@mas-delivery-key-help").wrap().left().row();
        TextField key = new TextField(fields.key);
        key.setPasswordMode(true);
        key.setPasswordCharacter('*');
        if (Vars.android) {
            body.button("@mas-delivery-enter-key", mindustry.gen.Icon.editSmall, () -> AndroidTreeSyncStore.enterApiKey(
                    Core.bundle.get("mas-delivery-key"), key::setText)).minHeight(44f).row();
        } else body.add(key).row();
        TextField certificate = new TextField(fields.certificate);
        body.collapser(section -> {
            section.add("@mas-delivery-cert").growX().wrap().left().row();
            section.add(certificate).growX();
        }, false, () -> address.getText().trim().startsWith("https://")).row();
        body.button("@mas-delivery-connect", mindustry.gen.Icon.zoom, () -> {
            DeliveryConnection candidate = new DeliveryConnection();
            candidate.endpoint = address.getText().trim();
            candidate.key = key.getText().trim();
            candidate.certificate = candidate.endpoint.startsWith("https://") ? certificate.getText().trim() : "";
            int attempt = ++request;
            body.clearChildren();
            body.add("@mas-delivery-loading").wrap().row();
            Threads.daemon(() -> {
                try {
                    Seq<DeliveryConnection.Choice> choices = candidate.choices();
                    Core.app.post(() -> {
                        if (isShown() && request == attempt) choose(candidate, choices);
                    });
                } catch (Exception error) {
                    String message = "key".equals(error.getMessage()) ? "mas-delivery-denied"
                            : error instanceof javax.net.ssl.SSLException || "certificate".equals(error.getMessage()) ? "mas-delivery-cert-error"
                            : "endpoint".equals(error.getMessage()) ? "mas-delivery-endpoint" : "mas-delivery-unavailable";
                    Core.app.post(() -> {
                        if (isShown() && request == attempt) {
                            form(candidate);
                            Vars.ui.showInfo(Core.bundle.get(message));
                        }
                    });
                }
            });
        }).minHeight(48f).row();
    }

    private void choose(DeliveryConnection candidate, Seq<DeliveryConnection.Choice> choices) {
        body.clearChildren();
        body.add(choices.isEmpty() ? "@mas-delivery-empty" : "@mas-delivery-choose").wrap().left().row();
        for (DeliveryConnection.Choice choice : choices) {
            String label = Core.bundle.format("mas-delivery-selected", caption(choice.folderLabel, choice.folder),
                    caption(choice.name, shortId(choice.device)));
            body.button(label, mindustry.gen.Icon.link, () -> {
                candidate.folder = choice.folder;
                candidate.folderLabel = choice.folderLabel;
                candidate.receiver = choice.device;
                candidate.receiverLabel = choice.name;
                try {
                    candidate.save();
                    form();
                } catch (Exception error) {
                    Vars.ui.showInfo("@mas-delivery-storage");
                }
            }).minHeight(52f).row();
        }
        body.button("@back", mindustry.gen.Icon.leftSmall, this::form).row();
    }

    private void disconnectButton() {
        body.button("@mas-delivery-disconnect", mindustry.gen.Icon.cancelSmall, () -> {
            try {
                DeliveryConnection.disconnect();
                form();
            } catch (Exception error) {
                Vars.ui.showInfo("@mas-delivery-storage");
            }
        }).minHeight(48f).row();
    }

    private static String shortId(String id) {
        return id.substring(0, Math.min(7, id.length()));
    }

    private static String caption(String label, String id) {
        return (label.isEmpty() || label.equals(id) ? id : label + " (" + id + ")").replace("[", "[[");
    }
}

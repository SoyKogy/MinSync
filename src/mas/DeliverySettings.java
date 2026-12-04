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
        cont.pane(body).grow();
        body.defaults().width(Math.min(430f, Core.graphics.getWidth() / Scl.scl() * 0.82f)).pad(4f);
        buttons.button("@close", this::hide).minWidth(130f).minHeight(48f);
        addCloseListener();
        hidden(() -> request++);
        form();
    }

    private void form() {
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
            disconnectButton();
        }
        body.add("@mas-delivery-help").wrap().left().row();
        body.add("@mas-delivery-url").left().row();
        TextField address = new TextField(saved.endpoint);
        body.add(address).row();
        body.add("@mas-delivery-key").left().row();
        TextField key = new TextField(saved.key);
        key.setPasswordMode(true);
        key.setPasswordCharacter('*');
        if (Vars.android) {
            body.button("@mas-delivery-enter-key", () -> AndroidTreeSyncStore.enterApiKey(
                    Core.bundle.get("mas-delivery-key"), key::setText)).minHeight(44f).row();
        } else body.add(key).row();
        body.add("@mas-delivery-cert").wrap().left().row();
        TextField certificate = new TextField(saved.certificate);
        body.add(certificate).row();
        body.button("@mas-delivery-connect", () -> {
            DeliveryConnection candidate = new DeliveryConnection();
            candidate.endpoint = address.getText().trim();
            candidate.key = key.getText().trim();
            candidate.certificate = certificate.getText().trim();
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
                            form();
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
            String label = caption(choice.folderLabel, choice.folder) + "\n" + caption(choice.name, shortId(choice.device));
            body.button(label, () -> {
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
        body.button("@back", this::form).row();
    }

    private void disconnectButton() {
        body.button("@mas-delivery-disconnect", () -> {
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

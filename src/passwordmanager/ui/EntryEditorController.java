package passwordmanager.ui;

import java.io.IOException;
import java.util.Locale;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import passwordmanager.generator.PasswordGenerator;
import passwordmanager.twofactor.Totp;
import passwordmanager.vault.Entry;

/** Add or edit an entry. */
public final class EntryEditorController {

    private final App app;
    private final PasswordGenerator generator = new PasswordGenerator();
    private Entry original;

    @FXML private SealView seal;
    @FXML private Label title;
    @FXML private TextField site;
    @FXML private TextField username;
    @FXML private PasswordField password;
    @FXML private TextField passwordShown;
    @FXML private Button reveal;
    @FXML private PasswordField totp;
    @FXML private Label error;

    public EntryEditorController(App app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        seal.setSeed(app.vault().salt());
        passwordShown.textProperty().bindBidirectional(password.textProperty());
        for (TextField field : new TextField[] {site, username, password, totp}) {
            field.textProperty().addListener((obs, old, text) -> error.setVisible(false));
        }
        setRevealed(false);
        Platform.runLater(site::requestFocus);
    }

    /** @param entry the entry to edit, or null for a new one */
    void edit(Entry entry) {
        original = entry;
        title.setText(entry == null ? "New entry" : "Edit " + entry.site());
        if (entry != null) {
            site.setText(entry.site());
            username.setText(entry.username());
            password.setText(entry.password());
            totp.setText(entry.totp());
        }
    }

    @FXML
    private void onGenerate() {
        password.setText(generator.generate(PasswordGenerator.Options.DEFAULT));
        setRevealed(true);
    }

    @FXML
    private void onReveal() {
        setRevealed(!passwordShown.isVisible());
    }

    @FXML
    private void onSave() {
        String siteName = site.getText().strip();
        if (siteName.isEmpty()) {
            showError("Site is required");
            site.requestFocus();
            return;
        }
        if (password.getText().isEmpty()) {
            showError("Password is required");
            (passwordShown.isVisible() ? passwordShown : password).requestFocus();
            return;
        }
        String key = totp.getText().strip();
        if (!key.isEmpty()) {
            try {
                Totp.parse(key);
            } catch (IllegalArgumentException e) {
                showError(e.getMessage());
                totp.requestFocus();
                return;
            }
            if (!key.regionMatches(true, 0, "otpauth://", 0, 10)) {
                key = key.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
            }
        }
        Entry entry = new Entry(siteName, username.getText().strip(), password.getText(), key);
        try {
            if (original == null) {
                app.vault().add(entry);
            } else {
                app.vault().replace(original, entry);
            }
        } catch (IOException e) {
            showError("Save failed: " + e.getMessage());
            return;
        }
        app.showVault(entry, "Saved " + entry.site());
    }

    @FXML
    private void onCancel() {
        app.showVault(original, null);
    }

    private void setRevealed(boolean revealed) {
        passwordShown.setVisible(revealed);
        passwordShown.setManaged(revealed);
        password.setVisible(!revealed);
        password.setManaged(!revealed);
        reveal.setText(revealed ? "Hide" : "Show");
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisible(true);
    }
}

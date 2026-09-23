package passwordmanager.ui;

import java.io.IOException;
import java.util.Arrays;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import passwordmanager.vault.Vault;
import passwordmanager.vault.WrongPasswordException;

/** Unlocks an existing vault with its master password. */
public final class UnlockController {

    private final App app;

    @FXML private OrbitView orbits;
    @FXML private PasswordField password;
    @FXML private Button unlock;
    @FXML private Label message;

    public UnlockController(App app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        try {
            orbits.setSeed(Vault.readSalt(app.vaultFile()));
            orbits.setDots(app.lastEntryCount());
        } catch (IOException e) {
            showError("Unrecognized vault file");
            password.setDisable(true);
            unlock.setDisable(true);
        }
        password.textProperty().addListener((obs, old, text) -> {
            if (!text.isEmpty()) {
                message.setVisible(false);
            }
        });
        Platform.runLater(password::requestFocus);
    }

    void showMessage(String text) {
        if (text != null && !unlock.isDisabled()) {
            message.getStyleClass().remove("error");
            message.setText(text);
            message.setVisible(true);
        }
    }

    @FXML
    private void onUnlock() {
        if (password.getText().isEmpty()) {
            showError("Enter your master password");
            return;
        }
        char[] master = password.getText().toCharArray();
        Task<Vault> task = new Task<>() {
            @Override
            protected Vault call() throws Exception {
                try {
                    return Vault.unlock(app.vaultFile(), master);
                } finally {
                    Arrays.fill(master, '\0');
                }
            }
        };
        task.setOnSucceeded(event -> app.unlocked(task.getValue()));
        task.setOnFailed(event -> {
            setBusy(false);
            if (task.getException() instanceof WrongPasswordException) {
                showError("Wrong master password");
            } else {
                showError("Could not open vault: " + task.getException().getMessage());
            }
            password.clear();
            password.requestFocus();
        });
        setBusy(true);
        app.runInBackground(task);
    }

    private void setBusy(boolean busy) {
        password.setDisable(busy);
        unlock.setDisable(busy);
        unlock.setText(busy ? "Unlocking..." : "Unlock");
        if (busy) {
            message.setVisible(false);
        }
    }

    private void showError(String text) {
        if (!message.getStyleClass().contains("error")) {
            message.getStyleClass().add("error");
        }
        message.setText(text);
        message.setVisible(true);
    }
}

package passwordmanager.ui;

import java.util.Arrays;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import passwordmanager.vault.Vault;

/** First run: choose a master password and create the vault. */
public final class SetupController {

    static final int MIN_MASTER_LENGTH = 12;

    private final App app;
    private final byte[] salt = Vault.newSalt();

    @FXML private SealView seal;
    @FXML private PasswordField password;
    @FXML private PasswordField confirm;
    @FXML private Button create;
    @FXML private Label error;

    public SetupController(App app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        seal.setSeed(salt);
        password.textProperty().addListener((obs, old, text) -> error.setVisible(false));
        confirm.textProperty().addListener((obs, old, text) -> error.setVisible(false));
        Platform.runLater(password::requestFocus);
    }

    @FXML
    private void onCreate() {
        if (password.getText().length() < MIN_MASTER_LENGTH) {
            showError("Must be at least " + MIN_MASTER_LENGTH + " characters");
            password.requestFocus();
            return;
        }
        if (!password.getText().equals(confirm.getText())) {
            confirm.clear(); // clear first; editing a field hides the error
            confirm.requestFocus();
            showError("Passwords don't match");
            return;
        }
        char[] master = password.getText().toCharArray();
        Task<Vault> task = new Task<>() {
            @Override
            protected Vault call() throws Exception {
                try {
                    return Vault.create(app.vaultFile(), master, salt);
                } finally {
                    Arrays.fill(master, '\0');
                }
            }
        };
        task.setOnSucceeded(event -> app.unlocked(task.getValue()));
        task.setOnFailed(event -> {
            setBusy(false);
            showError("Could not create vault: " + task.getException().getMessage());
        });
        setBusy(true);
        app.runInBackground(task);
    }

    private void setBusy(boolean busy) {
        password.setDisable(busy);
        confirm.setDisable(busy);
        create.setDisable(busy);
        create.setText(busy ? "Creating..." : "Create vault");
        if (busy) {
            error.setVisible(false);
        }
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisible(true);
    }
}

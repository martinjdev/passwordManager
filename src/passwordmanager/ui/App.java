package passwordmanager.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import javafx.util.Duration;
import passwordmanager.vault.Entry;
import passwordmanager.vault.Vault;

/** Window, navigation and session state. Controllers receive this through their constructor. */
public final class App {

    static final Duration AUTO_LOCK = Duration.minutes(5);

    private final Stage stage;
    private final Scene scene;
    private final Path vaultFile;
    private final ClipboardGuard clipboard = new ClipboardGuard();
    private final PauseTransition idleTimer = new PauseTransition(AUTO_LOCK);
    private Vault vault;

    public App(Stage stage, Path vaultFile) {
        this.stage = stage;
        this.vaultFile = vaultFile;
        this.scene = new Scene(new Pane(), 1000, 640);
        scene.getStylesheets().add(App.class.getResource("app.css").toExternalForm());
        scene.addEventFilter(InputEvent.ANY, event -> {
            if (vault != null) {
                idleTimer.playFromStart();
            }
        });
        idleTimer.setOnFinished(event ->
                lock("Locked after " + (int) AUTO_LOCK.toMinutes() + " minutes of inactivity"));
        stage.setOnHidden(event -> clipboard.clearNow());
        stage.setTitle("Password Manager");
        stage.setMinWidth(820);
        stage.setMinHeight(560);
        stage.setScene(scene);
    }

    public void start() {
        if (Files.exists(vaultFile)) {
            showUnlock(null);
        } else {
            showSetup();
        }
        stage.show();
    }

    Path vaultFile() {
        return vaultFile;
    }

    Vault vault() {
        if (vault == null) {
            throw new IllegalStateException("The vault is locked");
        }
        return vault;
    }

    ClipboardGuard clipboard() {
        return clipboard;
    }

    void unlocked(Vault unlockedVault) {
        vault = unlockedVault;
        idleTimer.playFromStart();
        showVault(null, null);
    }

    void lock(String message) {
        idleTimer.stop();
        clipboard.clearNow();
        if (vault != null) {
            vault.lock();
            vault = null;
        }
        showUnlock(message);
    }

    void runInBackground(Task<?> task) {
        Thread thread = new Thread(task, "vault-worker");
        thread.setDaemon(true);
        thread.start();
    }

    void showSetup() {
        show("setup.fxml");
    }

    void showUnlock(String message) {
        UnlockController controller = show("unlock.fxml");
        controller.showMessage(message);
    }

    void showVault(Entry selected, String status) {
        VaultController controller = show("vault.fxml");
        controller.select(selected);
        controller.showStatus(status);
    }

    void showEditor(Entry entry) {
        EntryEditorController controller = show("entry-editor.fxml");
        controller.edit(entry);
    }

    void showGenerator() {
        show("generator.fxml");
    }

    private <T> T show(String fxml) {
        FXMLLoader loader = new FXMLLoader(App.class.getResource(fxml));
        loader.setControllerFactory(type -> {
            try {
                return type.getConstructor(App.class).newInstance(this);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Can't create " + type.getName(), e);
            }
        });
        try {
            Parent root = loader.load();
            scene.setRoot(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't load " + fxml, e);
        }
        return loader.getController();
    }
}

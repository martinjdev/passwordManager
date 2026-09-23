package passwordmanager.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.input.InputEvent;
import javafx.scene.layout.Pane;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import javafx.util.Duration;
import passwordmanager.vault.Entry;
import passwordmanager.vault.Vault;

/** Window, navigation and session state. Controllers receive this through their constructor. */
public final class App {

    static final Duration AUTO_LOCK = Duration.minutes(5);
    private static final String MOON = "M20 14.5 A8.5 8.5 0 1 1 9.5 4 A6.5 6.5 0 0 0 20 14.5 Z";
    private static final String SUN = "M12 8 A4 4 0 1 1 12 16 A4 4 0 1 1 12 8 Z M12 2.5 V4.5 M12 19.5 V21.5"
            + " M2.5 12 H4.5 M19.5 12 H21.5 M5.3 5.3 L6.7 6.7 M17.3 17.3 L18.7 18.7 M5.3 18.7 L6.7 17.3 M17.3 6.7 L18.7 5.3";

    private final Stage stage;
    private final Scene scene;
    private final Path vaultFile;
    private final ClipboardGuard clipboard = new ClipboardGuard();
    private final PauseTransition idleTimer = new PauseTransition(AUTO_LOCK);
    private final Settings settings;
    private boolean dark;
    private Vault vault;
    private int lastEntryCount; // for the lock screen; kept in memory only

    public App(Stage stage, Path vaultFile, Settings settings) {
        this.stage = stage;
        this.vaultFile = vaultFile;
        this.settings = settings;
        this.dark = "dark".equals(settings.get("theme"));
        this.scene = new Scene(new Pane(), 1000, 640);
        applyTheme();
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

    int lastEntryCount() {
        return lastEntryCount;
    }

    Palette palette() {
        return dark ? Palette.DARK : Palette.LIGHT;
    }

    void toggleTheme() {
        dark = !dark;
        settings.put("theme", dark ? "dark" : "light");
        applyTheme();
    }

    // dark.css only overrides color variables from app.css.
    private void applyTheme() {
        scene.getStylesheets().setAll(App.class.getResource("app.css").toExternalForm());
        if (dark) {
            scene.getStylesheets().add(App.class.getResource("dark.css").toExternalForm());
        }
        decorate(scene.getRoot());
    }

    // Sets up theme buttons and recolors canvas views after a screen loads or the theme changes.
    private void decorate(Parent root) {
        for (Node node : root.lookupAll(".theme-toggle")) {
            Button button = (Button) node;
            String label = dark ? "Switch to light mode" : "Switch to dark mode";
            SVGPath icon = new SVGPath();
            icon.setContent(dark ? SUN : MOON);
            icon.getStyleClass().add("theme-icon");
            button.setGraphic(icon);
            button.setTooltip(new Tooltip(label));
            button.setAccessibleText(label);
            button.setOnAction(event -> toggleTheme());
        }
        for (Node node : root.lookupAll(".seal")) {
            ((SealView) node).setPalette(palette());
        }
        for (Node node : root.lookupAll(".orbits")) {
            ((OrbitView) node).setPalette(palette());
        }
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
            lastEntryCount = vault.entries().size();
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
            decorate(root);
            scene.setRoot(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't load " + fxml, e);
        }
        return loader.getController();
    }
}

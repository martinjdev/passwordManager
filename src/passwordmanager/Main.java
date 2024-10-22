package passwordmanager;

import java.nio.file.Path;
import java.util.Locale;

import javafx.application.Application;
import javafx.stage.Stage;
import passwordmanager.ui.App;

public final class Main extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        new App(stage, vaultLocation()).start();
    }

    /** {@code $PM_VAULT} if set, otherwise the per-user data folder. */
    static Path vaultLocation() {
        String override = System.getenv("PM_VAULT");
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        return appFolder("XDG_DATA_HOME", ".local/share").resolve("vault.dat");
    }

    // XDG on Linux, %APPDATA% on Windows, Application Support on macOS
    private static Path appFolder(String xdgVariable, String xdgDefault) {
        Path home = Path.of(System.getProperty("user.home"));
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return (appData != null ? Path.of(appData) : home).resolve("PasswordManager");
        }
        if (os.contains("mac")) {
            return home.resolve("Library/Application Support/PasswordManager");
        }
        String xdg = System.getenv(xdgVariable);
        Path base = xdg != null && !xdg.isBlank() ? Path.of(xdg) : home.resolve(xdgDefault);
        return base.resolve("password-manager");
    }
}

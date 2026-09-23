package passwordmanager;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import javafx.application.Application;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import passwordmanager.ui.App;
import passwordmanager.ui.Settings;

public final class Main extends Application {

    private static final List<String> FONTS = List.of(
            "AtkinsonHyperlegible-Regular.ttf",
            "AtkinsonHyperlegible-Bold.ttf",
            "AtkinsonHyperlegibleMono-Regular.ttf",
            "AtkinsonHyperlegibleMono-Medium.ttf");

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        loadFonts();
        new App(stage, vaultLocation(), new Settings(settingsLocation())).start();
    }

    /** {@code $PM_VAULT} if set, otherwise the per-user data folder. */
    static Path vaultLocation() {
        String override = System.getenv("PM_VAULT");
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        return appFolder("XDG_DATA_HOME", ".local/share").resolve("vault.dat");
    }

    static Path settingsLocation() {
        return appFolder("XDG_CONFIG_HOME", ".config").resolve("settings.properties");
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

    private static void loadFonts() {
        for (String font : FONTS) {
            try (InputStream in = App.class.getResourceAsStream("fonts/" + font)) {
                if (in == null || Font.loadFont(in, 14) == null) {
                    throw new IllegalStateException("Couldn't load font " + font);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}

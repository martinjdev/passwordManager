package passwordmanager.ui;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Non-secret preferences such as the theme, stored as a properties file. */
public final class Settings {

    private final Path file;
    private final Properties values = new Properties();

    public Settings(Path file) {
        this.file = file;
        try (Reader in = Files.newBufferedReader(file)) {
            values.load(in);
        } catch (IOException e) {
            // No settings yet; use defaults.
        }
    }

    String get(String key) {
        return values.getProperty(key);
    }

    void put(String key, String value) {
        values.setProperty(key, value);
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            try (Writer out = Files.newBufferedWriter(file)) {
                values.store(out, "Password Manager settings");
            }
        } catch (IOException e) {
            // Not critical; keep running with the in-memory value.
        }
    }
}

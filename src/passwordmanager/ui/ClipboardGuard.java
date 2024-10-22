package passwordmanager.ui;

import javafx.animation.PauseTransition;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.util.Duration;

/** Clipboard access. Copied passwords are cleared after a delay. */
final class ClipboardGuard {

    static final int CLEAR_AFTER_SECONDS = 30;

    private final PauseTransition timer = new PauseTransition(Duration.seconds(CLEAR_AFTER_SECONDS));
    private String secret;

    ClipboardGuard() {
        timer.setOnFinished(event -> clearNow());
    }

    void copy(String text) {
        put(text);
    }

    void copySecret(String password) {
        put(password);
        secret = password;
        timer.playFromStart();
    }

    // Only clears if the clipboard still holds our password, not something copied since.
    void clearNow() {
        timer.stop();
        Clipboard clipboard = Clipboard.getSystemClipboard();
        if (secret != null && secret.equals(clipboard.getString())) {
            clipboard.clear();
        }
        secret = null;
    }

    private static void put(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }
}

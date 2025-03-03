package passwordmanager.ui;

import java.util.List;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import passwordmanager.generator.PasswordGenerator;
import passwordmanager.generator.PasswordGenerator.Options;

/** Standalone password generator. */
public final class GeneratorController {

    private final App app;
    private final PasswordGenerator generator = new PasswordGenerator();

    @FXML private SealView seal;
    @FXML private TextField output;
    @FXML private Label strength;
    @FXML private Slider length;
    @FXML private Label lengthValue;
    @FXML private CheckBox uppercase;
    @FXML private CheckBox lowercase;
    @FXML private CheckBox digits;
    @FXML private CheckBox symbols;
    @FXML private Label status;
    @FXML private Button copy;

    public GeneratorController(App app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        seal.setSeed(app.vault().salt());
        length.setMin(PasswordGenerator.MIN_LENGTH);
        length.setMax(PasswordGenerator.MAX_LENGTH);
        length.setValue(Options.DEFAULT.length());
        length.valueProperty().addListener((obs, old, value) -> {
            if (Math.round(value.doubleValue()) != Math.round(old.doubleValue())) {
                regenerate();
            }
        });
        List<CheckBox> kinds = List.of(uppercase, lowercase, digits, symbols);
        for (CheckBox kind : kinds) {
            kind.setSelected(true);
            kind.selectedProperty().addListener((obs, was, isSelected) -> {
                if (kinds.stream().noneMatch(CheckBox::isSelected)) {
                    kind.setSelected(true);
                    status.setText("At least one character set is required");
                    return;
                }
                regenerate();
            });
        }
        regenerate();
        Platform.runLater(copy::requestFocus);
    }

    @FXML
    private void regenerate() {
        Options options = new Options((int) Math.round(length.getValue()),
                uppercase.isSelected(), lowercase.isSelected(), digits.isSelected(), symbols.isSelected());
        output.setText(generator.generate(options));
        status.setText("");
        lengthValue.setText(options.length() + " characters");
        strength.setText("Entropy: " + Math.round(options.entropyBits()) + " bits");
    }

    @FXML
    private void onCopy() {
        app.clipboard().copySecret(output.getText());
        status.setText("Password copied, clears in " + ClipboardGuard.CLEAR_AFTER_SECONDS + "s");
    }

    @FXML
    private void onBack() {
        app.showVault(null, null);
    }
}

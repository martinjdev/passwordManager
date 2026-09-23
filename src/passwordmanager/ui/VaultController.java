package passwordmanager.ui;

import java.io.IOException;
import java.util.Comparator;
import java.util.Locale;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.util.Duration;
import passwordmanager.twofactor.Totp;
import passwordmanager.vault.Entry;

/** Main screen: entry list, search, and the selected entry. */
public final class VaultController {

    private static final String MASK = "\u2022".repeat(12); // fixed length; doesn't reveal the real one

    private final App app;
    private final ObservableList<Entry> entries = FXCollections.observableArrayList();
    private final FilteredList<Entry> filtered = new FilteredList<>(entries);
    private final PauseTransition statusTimer = new PauseTransition(Duration.seconds(10));
    private final Label listPlaceholder = new Label();
    private final Timeline totpTicker = new Timeline(new KeyFrame(Duration.millis(200), event -> updateTotp()));
    private Totp.Spec totpSpec;

    @FXML private SealView seal;
    @FXML private TextField search;
    @FXML private ListView<Entry> list;
    @FXML private Label count;
    @FXML private VBox details;
    @FXML private VBox emptyVault;
    @FXML private Label siteTitle;
    @FXML private Label usernameValue;
    @FXML private Button copyUsername;
    @FXML private Label passwordValue;
    @FXML private Button reveal;
    @FXML private VBox totpSection;
    @FXML private Label totpCode;
    @FXML private Arc totpArc;
    @FXML private Label totpSeconds;
    @FXML private Button copyTotp;
    @FXML private HBox actions;
    @FXML private HBox confirmDelete;
    @FXML private Label confirmText;
    @FXML private Button keep;
    @FXML private Button delete;
    @FXML private Label status;

    public VaultController(App app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        seal.setSeed(app.vault().salt());
        entries.setAll(app.vault().entries());
        SortedList<Entry> sorted = new SortedList<>(filtered,
                Comparator.comparing((Entry e) -> e.site().toLowerCase(Locale.ROOT))
                        .thenComparing(e -> e.username().toLowerCase(Locale.ROOT)));
        list.setItems(sorted);
        list.setCellFactory(view -> new EntryCell());
        listPlaceholder.getStyleClass().add("empty-state");
        listPlaceholder.setWrapText(true);
        list.setPlaceholder(listPlaceholder);
        list.getSelectionModel().selectedItemProperty().addListener((obs, old, entry) -> showDetails(entry));
        search.textProperty().addListener((obs, old, text) -> applyFilter(text));
        statusTimer.setOnFinished(event -> status.setText(""));
        totpTicker.setCycleCount(Animation.INDEFINITE);
        details.sceneProperty().addListener((obs, old, scene) -> {
            if (scene == null) {
                totpTicker.stop();
            }
        });
        applyFilter("");
        Platform.runLater(search::requestFocus);
    }

    void select(Entry entry) {
        if (entry != null && list.getItems().contains(entry)) {
            list.getSelectionModel().select(entry);
            list.scrollTo(entry);
        } else if (!list.getItems().isEmpty()) {
            list.getSelectionModel().selectFirst();
        }
        showDetails(list.getSelectionModel().getSelectedItem());
    }

    void showStatus(String text) {
        status.setText(text == null ? "" : text);
        statusTimer.playFromStart();
    }

    private void applyFilter(String text) {
        String query = text.strip().toLowerCase(Locale.ROOT);
        Entry selected = list.getSelectionModel().getSelectedItem();
        filtered.setPredicate(entry -> query.isEmpty()
                || entry.site().toLowerCase(Locale.ROOT).contains(query)
                || entry.username().toLowerCase(Locale.ROOT).contains(query));
        int shown = filtered.size();
        int total = entries.size();
        count.setText(query.isEmpty()
                ? total + (total == 1 ? " entry" : " entries")
                : shown + " of " + total + (total == 1 ? " entry" : " entries"));
        listPlaceholder.setText(total == 0 ? "" : "No matches");
        select(selected);
    }

    private void showDetails(Entry entry) {
        boolean hasEntry = entry != null;
        details.setVisible(hasEntry);
        emptyVault.setVisible(entries.isEmpty());
        setConfirmingDelete(false);
        if (!hasEntry) {
            return;
        }
        siteTitle.setText(entry.site());
        boolean hasUsername = !entry.username().isEmpty();
        usernameValue.setText(hasUsername ? entry.username() : "None");
        usernameValue.getStyleClass().remove("muted");
        if (!hasUsername) {
            usernameValue.getStyleClass().add("muted");
        }
        copyUsername.setDisable(!hasUsername);
        setRevealed(false);
        showTotp(entry);
    }

    private void showTotp(Entry entry) {
        totpSection.setVisible(entry.hasTotp());
        totpSection.setManaged(entry.hasTotp());
        totpTicker.stop();
        totpSpec = null;
        if (entry.hasTotp()) {
            try {
                totpSpec = Totp.parse(entry.totp());
            } catch (IllegalArgumentException e) {
                totpCode.setText("Invalid 2FA key");
            }
            totpArc.setVisible(totpSpec != null);
            copyTotp.setDisable(totpSpec == null);
            totpSeconds.setText("");
            if (totpSpec != null) {
                updateTotp();
                totpTicker.play();
            }
        }
    }

    private void updateTotp() {
        if (totpSpec == null) {
            return;
        }
        long millis = System.currentTimeMillis();
        long seconds = millis / 1000;
        String code = totpSpec.codeAt(seconds);
        totpCode.setText(code.substring(0, code.length() / 2) + " " + code.substring(code.length() / 2));
        double remaining = totpSpec.period() - (millis / 1000.0) % totpSpec.period();
        totpArc.setLength(-360 * remaining / totpSpec.period());
        int left = totpSpec.secondsLeft(seconds);
        totpSeconds.setText(left + " s");
        totpArc.getStyleClass().remove("ending");
        if (left <= 5) {
            totpArc.getStyleClass().add("ending");
        }
    }

    private Entry selected() {
        return list.getSelectionModel().getSelectedItem();
    }

    private void setRevealed(boolean revealed) {
        Entry entry = selected();
        passwordValue.setText(revealed && entry != null ? entry.password() : MASK);
        reveal.setText(revealed ? "Hide" : "Show");
    }

    @FXML
    private void onReveal() {
        setRevealed(MASK.equals(passwordValue.getText()));
    }

    @FXML
    private void onCopyUsername() {
        app.clipboard().copy(selected().username());
        showStatus("Username copied");
    }

    @FXML
    private void onCopyPassword() {
        app.clipboard().copySecret(selected().password());
        showStatus("Password copied, clears in " + ClipboardGuard.CLEAR_AFTER_SECONDS + "s");
    }

    @FXML
    private void onCopyTotp() {
        long now = System.currentTimeMillis() / 1000;
        app.clipboard().copySecret(totpSpec.codeAt(now));
        showStatus("2FA code copied");
    }

    @FXML
    private void onNew() {
        app.showEditor(null);
    }

    @FXML
    private void onEdit() {
        app.showEditor(selected());
    }

    @FXML
    private void onGenerator() {
        app.showGenerator();
    }

    @FXML
    private void onLock() {
        app.lock(null);
    }

    @FXML
    private void onDelete() {
        confirmText.setText("Delete " + selected().site() + "?");
        setConfirmingDelete(true);
        keep.requestFocus(); // default to the safe option
    }

    @FXML
    private void onKeep() {
        setConfirmingDelete(false);
        delete.requestFocus();
    }

    @FXML
    private void onConfirmDelete() {
        Entry entry = selected();
        try {
            app.vault().remove(entry);
        } catch (IOException e) {
            showStatus("Delete failed: " + e.getMessage());
            return;
        }
        entries.remove(entry);
        applyFilter(search.getText());
        showStatus("Deleted " + entry.site());
    }

    private void setConfirmingDelete(boolean confirming) {
        actions.setVisible(!confirming);
        actions.setManaged(!confirming);
        confirmDelete.setVisible(confirming);
        confirmDelete.setManaged(confirming);
    }

    /** List cell: site, username, and a 2FA tag. */
    private static final class EntryCell extends ListCell<Entry> {
        private final Label site = new Label();
        private final Label tag = new Label("2FA");
        private final Label username = new Label();
        private final Region spacer = new Region();
        private final VBox box = new VBox(2, new HBox(6, site, spacer, tag), username);

        EntryCell() {
            site.getStyleClass().add("entry-site");
            tag.getStyleClass().add("tag");
            username.getStyleClass().add("entry-user");
            HBox.setHgrow(spacer, Priority.ALWAYS);
        }

        @Override
        protected void updateItem(Entry entry, boolean empty) {
            super.updateItem(entry, empty);
            if (empty || entry == null) {
                setGraphic(null);
            } else {
                site.setText(entry.site());
                tag.setVisible(entry.hasTotp());
                username.setText(entry.username().isEmpty() ? "No username" : entry.username());
                setGraphic(box);
            }
        }
    }
}

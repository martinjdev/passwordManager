module passwordmanager {
    requires transitive javafx.controls;
    requires javafx.fxml;

    exports passwordmanager to javafx.graphics;
    opens passwordmanager.ui to javafx.fxml;
}

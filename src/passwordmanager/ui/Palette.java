package passwordmanager.ui;

import javafx.scene.paint.Color;

/** Colors for the canvas-drawn views. Keep in sync with app.css and dark.css. */
record Palette(Color ink, Color green, Color rule) {

    static final Palette LIGHT = new Palette(Color.web("#1B2A41"), Color.web("#2E6B57"), Color.web("#BAC3B8"));
    static final Palette DARK = new Palette(Color.web("#C9D3E0"), Color.web("#6FB59A"), Color.web("#334155"));
}

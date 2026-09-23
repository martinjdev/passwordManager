package passwordmanager.ui;

import java.nio.ByteBuffer;
import java.util.SplittableRandom;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;

/**
 * The vault seal with one dot orbiting it per saved entry. The count is only known after an
 * unlock and is never saved, so a fresh launch shows the seal alone.
 */
public final class OrbitView extends Region {

    static final int MAX_DOTS = 36;
    private static final int ORBITS = 4;
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    private final SealView seal = new SealView();
    private final Canvas canvas = new Canvas();
    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            if (start < 0) {
                start = now;
            }
            elapsed = (now - start) / 1e9;
            drawDots();
        }
    };
    private long start = -1;
    private double elapsed;
    private long seed;
    private int dots;
    private Palette palette = Palette.LIGHT;

    public OrbitView() {
        getStyleClass().add("orbits");
        getChildren().addAll(canvas, seal);
        sceneProperty().addListener((obs, old, scene) -> updateTimer());
    }

    public void setSeed(byte[] salt) {
        seal.setSeed(salt);
        seed = ByteBuffer.wrap(salt).getLong();
        requestLayout();
    }

    public void setDots(int count) {
        dots = Math.max(0, Math.min(count, MAX_DOTS));
        requestLayout();
        updateTimer();
    }

    void setPalette(Palette palette) {
        this.palette = palette;
        seal.setPalette(palette);
        drawDots();
    }

    @Override
    protected void layoutChildren() {
        double width = getWidth();
        double height = getHeight();
        canvas.setWidth(width);
        canvas.setHeight(height);
        double size = Math.min(width, height);
        double sealSize = dots == 0 ? size : size * 0.59;
        seal.resizeRelocate((width - sealSize) / 2, (height - sealSize) / 2, sealSize, sealSize);
        drawDots();
    }

    private void updateTimer() {
        if (getScene() != null && dots > 0) {
            timer.start();
        } else {
            timer.stop();
        }
    }

    private void drawDots() {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        double size = Math.min(width, height);
        if (dots == 0 || size < 50) {
            return;
        }
        double cx = width / 2;
        double cy = height / 2;
        double radius = 4.5 * size / 560;

        g.setStroke(palette.rule());
        g.setLineWidth(0.8);
        for (int orbit = 0; orbit < Math.min(dots, ORBITS); orbit++) {
            double r = orbitRadius(orbit, size);
            g.strokeOval(cx - r, cy - r, r * 2, r * 2);
        }

        for (int i = 0; i < dots; i++) {
            int orbit = i % ORBITS;
            int slot = i / ORBITS;
            // Outer orbits are slower. Golden-angle spacing keeps the dots spread out
            // without moving the existing ones when a new entry is added.
            double offset = new SplittableRandom(seed + orbit).nextDouble() * 2 * Math.PI;
            double period = 160 * Math.pow(orbit + 1, 1.5);
            double angle = offset + slot * GOLDEN_ANGLE + 2 * Math.PI * elapsed / period;
            double r = orbitRadius(orbit, size);
            double x = cx + r * Math.cos(angle);
            double y = cy + r * Math.sin(angle);
            g.setFill(i % 2 == 0 ? palette.green() : palette.ink());
            g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        }
    }

    private static double orbitRadius(int orbit, double size) {
        return size * (0.33 + 0.048 * orbit);
    }
}

package passwordmanager.ui;

import java.nio.ByteBuffer;
import java.util.SplittableRandom;
import java.util.function.DoubleUnaryOperator;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;

/**
 * Draws a line-art seal whose shape is derived from the vault's salt, so each vault has its
 * own pattern. The salt is stored unencrypted in the vault header, so this reveals nothing.
 */
public final class SealView extends Region {

    private static final int STEPS = 1800;

    private final Canvas canvas = new Canvas();
    private long seed;
    private Palette palette = Palette.LIGHT;

    public SealView() {
        getStyleClass().add("seal");
        getChildren().add(canvas);
    }

    public void setSeed(byte[] salt) {
        seed = ByteBuffer.wrap(salt).getLong();
        draw();
    }

    void setPalette(Palette palette) {
        this.palette = palette;
        draw();
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        draw();
    }

    private void draw() {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        double radius = Math.min(width, height) * 0.46;
        if (radius < 4) {
            return;
        }
        double cx = width / 2;
        double cy = height / 2;
        SplittableRandom random = new SplittableRandom(seed);
        boolean small = radius < 40; // top-bar size, fewer lines
        g.setLineWidth(small ? 0.6 : 0.7);

        // Outer band
        int waves = 15 + random.nextInt(10);
        int strands = small ? 5 : 10 + random.nextInt(6);
        double depth = radius * (0.06 + 0.03 * random.nextDouble());
        int lobes = 3 + random.nextInt(4);
        double swell = radius * (0.02 + 0.02 * random.nextDouble());
        g.setStroke(palette.green());
        for (int s = 0; s < strands; s++) {
            double phase = 2 * Math.PI * s / strands;
            ring(g, cx, cy, t -> radius * 0.84 + depth * Math.sin(waves * t + phase) + swell * Math.cos(lobes * t));
        }

        // Middle band
        int petals = 7 + random.nextInt(6);
        int layers = 8 + random.nextInt(5);
        double mid = radius * (0.58 + 0.04 * random.nextDouble());
        double reach = radius * (0.10 + 0.04 * random.nextDouble());
        g.setStroke(palette.ink());
        for (int s = 0; s < (small ? 0 : layers); s++) {
            double phase = 2 * Math.PI * s / layers;
            ring(g, cx, cy, t -> mid + reach * Math.sin(petals * t + phase) + swell * Math.cos(lobes * t));
        }

        // Center
        int points = 5 + random.nextInt(5);
        int copies = small ? 3 : 6 + random.nextInt(4);
        double core = radius * (0.22 + 0.04 * random.nextDouble());
        double spike = radius * (0.12 + 0.04 * random.nextDouble());
        g.setStroke(palette.green());
        for (int s = 0; s < copies; s++) {
            double phase = 2 * Math.PI * s / (copies * points);
            ring(g, cx, cy, t -> core + spike * Math.cos(points * (t + phase)));
        }

        // Border
        g.setStroke(palette.ink());
        g.strokeOval(cx - radius, cy - radius, radius * 2, radius * 2);
        double inset = radius * 0.965;
        g.strokeOval(cx - inset, cy - inset, inset * 2, inset * 2);
    }

    // Strokes a closed curve defined in polar coordinates as r(t), t from 0 to 2*PI.
    private static void ring(GraphicsContext g, double cx, double cy, DoubleUnaryOperator r) {
        g.beginPath();
        for (int i = 0; i <= STEPS; i++) {
            double t = 2 * Math.PI * i / STEPS;
            double rho = r.applyAsDouble(t);
            double x = cx + rho * Math.cos(t);
            double y = cy + rho * Math.sin(t);
            if (i == 0) {
                g.moveTo(x, y);
            } else {
                g.lineTo(x, y);
            }
        }
        g.closePath();
        g.stroke();
    }
}

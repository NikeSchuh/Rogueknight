package io.github.nikeschuh.rogueknight.screen;

import java.util.Optional;

/** A 640x360 orthographic world with letterboxing and a whole-world-pixel camera. */
public final class WorldViewport {
    public static final int WIDTH = 640;
    public static final int HEIGHT = 360;

    /** Screen bounds use a bottom-left origin, like OpenGL. */
    public record Bounds(int x, int y, int width, int height) {}
    public record Point(double x, double y) {}

    private Bounds bounds = new Bounds(0, 0, 0, 0);
    private int screenHeight;
    private double cameraX;
    private double cameraY;

    public void resize(int width, int height) {
        screenHeight = Math.max(0, height);
        if (width <= 0 || height <= 0) {
            bounds = new Bounds(0, 0, 0, 0);
            return;
        }

        int scale = Math.min(width / WIDTH, height / HEIGHT);
        // Keep exact 16:9 even below 1x, where a fractional downscale is necessary.
        int aspectUnits = scale >= 1 ? 40 * scale : Math.min(width / 16, height / 9);
        int targetWidth = aspectUnits * 16;
        int targetHeight = aspectUnits * 9;
        bounds = new Bounds((width - targetWidth) / 2, (height - targetHeight) / 2,
            targetWidth, targetHeight);
    }

    public void follow(double x, double y) {
        cameraX = Math.round(x);
        cameraY = Math.round(y);
    }

    public Bounds bounds() { return bounds; }
    public double left() { return cameraX - WIDTH / 2.0; }
    public double bottom() { return cameraY - HEIGHT / 2.0; }

    /** Projects a visible world position to logical screen pixels, with bottom-left origin. */
    public Optional<Point> project(double x, double y) {
        double localX = x - left(), localY = y - bottom();
        if (bounds.width() == 0 || bounds.height() == 0
            || !(localX >= 0 && localX <= WIDTH && localY >= 0 && localY <= HEIGHT)) return Optional.empty();
        return Optional.of(new Point(bounds.x() + localX * bounds.width() / WIDTH,
            bounds.y() + localY * bounds.height() / HEIGHT));
    }

    /** Converts a logical window coordinate (mouse origin top left); ignores the black bars. */
    public Optional<Point> unproject(double mouseX, double mouseY) {
        int top = screenHeight - bounds.y() - bounds.height();
        if (bounds.width() == 0 || bounds.height() == 0
            || !(mouseX >= bounds.x() && mouseX < bounds.x() + bounds.width())
            || !(mouseY >= top && mouseY < top + bounds.height())) {
            return Optional.empty();
        }
        double x = left() + (mouseX - bounds.x()) * WIDTH / bounds.width();
        double y = bottom() + HEIGHT - (mouseY - top) * HEIGHT / bounds.height();
        return Optional.of(new Point(x, y));
    }
}

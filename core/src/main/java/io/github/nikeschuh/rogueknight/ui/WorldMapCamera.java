package io.github.nikeschuh.rogueknight.ui;

/** UI-only camera. All inputs are logical pixels; map coordinates are y-up. */
public final class WorldMapCamera {
    public record Bounds(int x, int y, int width, int height) {
        public boolean contains(float px, float py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    public record Projection(Bounds bounds, float scale, float centerX, float centerY) {
        public float screenX(float x) { return middleX() + (x - centerX) * scale; }
        public float screenY(float y) { return middleY() + (y - centerY) * scale; }
        public float mapX(float x) { return centerX + (x - middleX()) / scale; }
        public float mapY(float y) { return centerY + (y - middleY()) / scale; }
        private float middleX() { return bounds.x() + bounds.width() * .5f; }
        private float middleY() { return bounds.y() + bounds.height() * .5f; }
    }

    private static final float MIN_ZOOM = .5f, MAX_ZOOM = 8f, START_ZOOM = 1.1f;
    private static final float ZOOM_STEP = 1.25f;
    private final float width;
    private final float height;
    private float x;
    private float y;
    private float zoom = START_ZOOM;

    public WorldMapCamera(float width, float height, float playerX, float playerY) {
        if (!(Float.isFinite(width) && width > 0 && Float.isFinite(height) && height > 0)) {
            throw new IllegalArgumentException("Invalid map bounds");
        }
        this.width = width;
        this.height = height;
        recenter(playerX, playerY);
    }

    public Projection project(Bounds bounds) {
        if (bounds.width() <= 0 || bounds.height() <= 0) throw new IllegalArgumentException("Empty map viewport");
        return new Projection(bounds, zoom * Math.min(bounds.width() / width, bounds.height() / height), x, y);
    }

    public void pan(Bounds bounds, float right, float up) {
        float scale = project(bounds).scale();
        recenter(x + right / scale, y + up / scale);
    }

    public void zoom(Bounds bounds, int steps, float anchorX, float anchorY) {
        if (steps == 0) return;
        var before = project(bounds);
        zoom = clamp((float) (zoom * Math.pow(ZOOM_STEP, steps)), MIN_ZOOM, MAX_ZOOM);
        var after = project(bounds);
        recenter(x + (before.mapX(anchorX) - after.mapX(anchorX)), y + (before.mapY(anchorY) - after.mapY(anchorY)));
    }

    public void recenter(float playerX, float playerY) {
        x = clamp(playerX, 0, width);
        y = clamp(playerY, 0, height);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}

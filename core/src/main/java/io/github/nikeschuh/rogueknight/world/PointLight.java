package io.github.nikeschuh.rogueknight.world;

/** Position, radius (world pixels), normalized RGB tint and normalized peak intensity. */
public record PointLight(float x, float y, float radius, float red, float green, float blue, float intensity) {
    public PointLight {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(radius) || radius <= 0
            || !unit(red) || !unit(green) || !unit(blue) || !unit(intensity)) {
            throw new IllegalArgumentException("Expected finite position, positive radius and color/intensity in [0,1]");
        }
    }

    private static boolean unit(float value) { return value >= 0 && value <= 1; }
}

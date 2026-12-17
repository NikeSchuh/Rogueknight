package io.github.nikeschuh.rogueknight.simulation;

/** Eight normalized digital directions plus idle. North is positive world Y. */
public enum WalkDirection {
    SOUTH_WEST(-1, -1), SOUTH(0, -1), SOUTH_EAST(1, -1),
    WEST(-1, 0), IDLE(0, 0), EAST(1, 0),
    NORTH_WEST(-1, 1), NORTH(0, 1), NORTH_EAST(1, 1);

    private static final WalkDirection[] BY_AXES = values();
    private final double unitX;
    private final double unitY;

    WalkDirection(int x, int y) {
        double scale = x != 0 && y != 0 ? 1.0 / Math.sqrt(2.0) : 1.0;
        unitX = x * scale;
        unitY = y * scale;
    }

    public static WalkDirection fromAxes(int x, int y) {
        if (x < -1 || x > 1 || y < -1 || y > 1) {
            throw new IllegalArgumentException("Movement directions must be -1, 0, or 1");
        }
        return BY_AXES[(y + 1) * 3 + x + 1];
    }

    public double unitX() { return unitX; }
    public double unitY() { return unitY; }
}

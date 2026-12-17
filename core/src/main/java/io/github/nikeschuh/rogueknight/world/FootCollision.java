package io.github.nikeschuh.rogueknight.world;

import java.util.List;

/** Sweeps a centered rectangle along X, then Y, against solid AABBs and the map edges. */
public final class FootCollision {
    public static final int WIDTH = 16;
    public static final int HEIGHT = 10;

    public record Position(double x, double y) {}

    private final double mapWidth;
    private final double mapHeight;
    private final List<RoomMap.Box> solids;

    public FootCollision(double mapWidth, double mapHeight, List<RoomMap.Box> solids) {
        if (!(mapWidth >= WIDTH && mapHeight >= HEIGHT)) {
            throw new IllegalArgumentException("Map must fit the player footprint");
        }
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
        this.solids = List.copyOf(solids);
    }

    public static FootCollision forRoom(RoomMap room) {
        return new FootCollision(room.width(), room.height(), room.collision());
    }

    public Position move(double x, double y, double dx, double dy) {
        double nextX = sweep(x, y, dx, WIDTH / 2.0, HEIGHT / 2.0, mapWidth, true);
        double nextY = sweep(y, nextX, dy, HEIGHT / 2.0, WIDTH / 2.0, mapHeight, false);
        return new Position(nextX, nextY);
    }

    public boolean canStand(double x, double y) {
        double halfX = WIDTH / 2.0;
        double halfY = HEIGHT / 2.0;
        if (!(x >= halfX && x <= mapWidth - halfX && y >= halfY && y <= mapHeight - halfY)) return false;
        for (var solid : solids) {
            if (overlaps(x, halfX, solid.x(), solid.width()) && overlaps(y, halfY, solid.y(), solid.height())) {
                return false;
            }
        }
        return true;
    }

    private double sweep(double start, double cross, double delta, double half, double crossHalf,
                         double mapLength, boolean horizontal) {
        if (delta == 0) return start;
        double end = Math.max(half, Math.min(start + delta, mapLength - half));
        for (var solid : solids) {
            double crossMin = horizontal ? solid.y() : solid.x();
            double crossSize = horizontal ? solid.height() : solid.width();
            if (!overlaps(cross, crossHalf, crossMin, crossSize)) continue;

            double min = horizontal ? solid.x() : solid.y();
            double size = horizontal ? solid.width() : solid.height();
            if (delta > 0) {
                double contact = min - half;
                if (start <= contact) end = Math.min(end, contact);
            } else {
                double contact = min + size + half;
                if (start >= contact) end = Math.max(end, contact);
            }
        }
        return end;
    }

    private static boolean overlaps(double center, double half, double min, double size) {
        return center + half > min && center - half < min + size;
    }
}

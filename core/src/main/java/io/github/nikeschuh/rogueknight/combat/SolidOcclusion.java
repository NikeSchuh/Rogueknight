package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;

/** Shared world-space segment test for weapon hits and enemy sight. Touching a solid blocks the ray. */
public final class SolidOcclusion {
    private record Span(double enter, double exit) {}

    private SolidOcclusion() {}

    public static boolean clear(double x, double y, double targetX, double targetY, Iterable<Bounds> solids) {
        double dx = targetX - x;
        double dy = targetY - y;
        double length = Math.hypot(dx, dy);
        return length == 0 || firstSolidDistance(x, y, dx / length, dy / length, length, solids) > length;
    }

    /** Direction components must be normalized. Returns infinity when the segment is unobstructed. */
    static double firstSolidDistance(double x, double y, double ux, double uy, double limit, Iterable<Bounds> solids) {
        double nearest = Double.POSITIVE_INFINITY;
        for (var solid : solids) nearest = Math.min(nearest, entryDistance(x, y, ux, uy, limit, solid));
        return nearest;
    }

    static double entryDistance(double x, double y, double ux, double uy, double limit, Bounds solid) {
        var xs = span(x, ux, solid.left(), solid.left() + solid.width());
        var ys = span(y, uy, solid.bottom(), solid.bottom() + solid.height());
        if (xs == null || ys == null) return Double.POSITIVE_INFINITY;
        double entry = Math.max(0, Math.max(xs.enter(), ys.enter()));
        double exit = Math.min(xs.exit(), ys.exit());
        return entry <= exit && entry <= limit ? entry : Double.POSITIVE_INFINITY;
    }

    private static Span span(double origin, double direction, double low, double high) {
        if (direction == 0) return origin < low || origin > high ? null
            : new Span(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
        double a = (low - origin) / direction;
        double b = (high - origin) / direction;
        return new Span(Math.min(a, b), Math.max(a, b));
    }
}

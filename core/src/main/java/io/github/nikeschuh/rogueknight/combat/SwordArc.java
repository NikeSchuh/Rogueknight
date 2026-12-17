package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;

import java.util.Objects;

/** A forward sector and a solid-obstacle segment test, independent of graphics. */
public record SwordArc(double x, double y, Direction direction, double reach, double halfAngleRadians) {
    public record Direction(double x, double y) {
        public Direction {
            double length = Math.hypot(x, y);
            if (!(length > 0) || !Double.isFinite(length)) throw new IllegalArgumentException("Invalid aim direction");
            x /= length;
            y /= length;
        }

        public Direction rotate(double angle) {
            double c = Math.cos(angle);
            double s = Math.sin(angle);
            return new Direction(x * c - y * s, x * s + y * c);
        }
    }

    public SwordArc {
        Objects.requireNonNull(direction, "sword direction");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !(reach > 0) || !Double.isFinite(reach)
            || !(halfAngleRadians > 0 && halfAngleRadians <= Math.PI / 2)) {
            throw new IllegalArgumentException("Invalid sword arc");
        }
    }

    /** Test the hurtbox center; a corner protruding around a wall cannot expose the whole actor. */
    public boolean reaches(Bounds hurtbox, Iterable<Bounds> solids) {
        return reachesPoint(hurtbox.left() + hurtbox.width() / 2, hurtbox.bottom() + hurtbox.height() / 2, solids);
    }

    public boolean reachesPoint(double targetX, double targetY, Iterable<Bounds> solids) {
        double dx = targetX - x;
        double dy = targetY - y;
        double length = Math.hypot(dx, dy);
        if (length == 0) return true;
        if (length > reach || dx * direction.x() + dy * direction.y() < Math.cos(halfAngleRadians) * length) {
            return false;
        }
        return SolidOcclusion.clear(x, y, targetX, targetY, solids);
    }

    /** Distance to the first solid, or the full reach if unobstructed. Used by the rendered arc. */
    public double visibleRadius(Direction ray, Iterable<Bounds> solids) {
        return Math.min(reach, SolidOcclusion.firstSolidDistance(x, y, ray.x(), ray.y(), reach, solids));
    }
}

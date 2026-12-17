package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

import java.util.List;
import java.util.Objects;

/** Immutable world-space shape consumed by both the ground warning and the active hit. */
public sealed interface GroundFootprint permits GroundFootprint.Wedge, GroundFootprint.Lane, GroundFootprint.Circle {
    Bounds extent();
    boolean contains(double x, double y);

    default boolean reaches(Bounds hurtbox) {
        return contains(hurtbox.left() + hurtbox.width() / 2, hurtbox.bottom() + hurtbox.height() / 2);
    }

    record Wedge(SwordArc arc, List<Bounds> solids) implements GroundFootprint {
        public Wedge {
            Objects.requireNonNull(arc, "arc");
            solids = List.copyOf(solids);
        }

        @Override public Bounds extent() {
            return around(arc.x(), arc.y(), arc.reach());
        }

        @Override public boolean contains(double x, double y) {
            return arc.reachesPoint(x, y, solids);
        }
    }

    record Lane(Point start, Direction direction, double length, double halfWidth,
                List<Bounds> solids) implements GroundFootprint {
        public Lane {
            Objects.requireNonNull(start, "lane start");
            Objects.requireNonNull(direction, "lane direction");
            requireDimension(length);
            requireDimension(halfWidth);
            solids = List.copyOf(solids);
        }

        @Override public Bounds extent() {
            double endX = start.x() + direction.x() * length;
            double endY = start.y() + direction.y() * length;
            double padX = Math.abs(direction.y()) * halfWidth;
            double padY = Math.abs(direction.x()) * halfWidth;
            return new Bounds(Math.min(start.x(), endX) - padX, Math.min(start.y(), endY) - padY,
                Math.abs(endX - start.x()) + 2 * padX, Math.abs(endY - start.y()) + 2 * padY);
        }

        @Override public boolean contains(double x, double y) {
            double dx = x - start.x();
            double dy = y - start.y();
            double forward = dx * direction.x() + dy * direction.y();
            double lateral = dy * direction.x() - dx * direction.y();
            return forward >= 0 && forward <= length && Math.abs(lateral) <= halfWidth
                && SolidOcclusion.clear(start.x(), start.y(), x, y, solids);
        }
    }

    record Circle(Point center, double radius) implements GroundFootprint {
        public Circle {
            Objects.requireNonNull(center, "circle center");
            requireDimension(radius);
        }

        @Override public Bounds extent() {
            return around(center.x(), center.y(), radius);
        }

        @Override public boolean contains(double x, double y) {
            return Math.hypot(x - center.x(), y - center.y()) <= radius;
        }
    }

    private static Bounds around(double x, double y, double radius) {
        return new Bounds(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    private static void requireDimension(double size) {
        if (!(size > 0) || !Double.isFinite(size)) throw new IllegalArgumentException("Invalid footprint size");
    }
}

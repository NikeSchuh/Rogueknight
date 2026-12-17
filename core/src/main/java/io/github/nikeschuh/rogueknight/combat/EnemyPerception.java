package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;

import java.util.Objects;

/** Shared fixed-tick sensing. Enemy AI can choose behavior from the current sample. */
public final class EnemyPerception {
    public enum Signal { NONE, SIGHT, HEARING, RETURN_HOME }

    public record Point(double x, double y) {
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Invalid world position");
        }

        double distanceTo(Point other) { return Math.hypot(x - other.x, y - other.y); }
    }

    public record Ranges(double sight, double hearing, double leash) {
        public Ranges {
            if (!(sight >= 0 && hearing >= 0 && leash > 0) || !Double.isFinite(sight)
                || !Double.isFinite(hearing) || !Double.isFinite(leash)) {
                throw new IllegalArgumentException("Invalid perception ranges");
            }
        }
    }

    /** Destination is null when no contact exists or when an observer rejects a target from its home. */
    public record Sample(Signal signal, Point destination) {}
    private static final Sample NO_CONTACT = new Sample(Signal.NONE, null);
    private final Point home;
    private final Ranges ranges;

    public EnemyPerception(Point home, Ranges ranges) {
        this.home = Objects.requireNonNull(home, "home");
        this.ranges = Objects.requireNonNull(ranges, "perception ranges");
    }

    public Point home() { return home; }

    /** Do not chase from outside the leash, or pursue a target beyond that leash. */
    public Sample sample(Point observer, Point target, boolean targetNoisy, Iterable<Bounds> solids) {
        double fromHome = home.distanceTo(observer);
        if (fromHome > ranges.leash()) return new Sample(Signal.RETURN_HOME, home);
        if (home.distanceTo(target) > ranges.leash()) {
            return fromHome > 0 ? new Sample(Signal.RETURN_HOME, home) : NO_CONTACT;
        }
        double distance = observer.distanceTo(target);
        if (distance <= ranges.sight() && SolidOcclusion.clear(observer.x(), observer.y(), target.x(), target.y(), solids)) {
            return new Sample(Signal.SIGHT, target);
        }
        if (targetNoisy && distance <= ranges.hearing()) return new Sample(Signal.HEARING, target);
        return NO_CONTACT;
    }
}

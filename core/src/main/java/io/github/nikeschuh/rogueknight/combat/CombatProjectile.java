package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

import java.util.Objects;

/** Non-piercing fixed-tick projectile that sweeps a square collision hull along its entire step. */
public final class CombatProjectile {
    public enum Status { FLYING, WALL, TARGET, EXPIRED }
    public record Step(Point from, Point to, Status status, Hit hit) {}

    private final Attacker shooter;
    private final Profile profile;
    private final Direction direction;
    private final double speed;
    private final double halfWidth;
    private int remainingTicks;
    private Point position;
    private Status status = Status.FLYING;

    public CombatProjectile(Point start, Direction direction, double pixelsPerTick, double halfWidth,
                            int lifetimeTicks, Attacker shooter, Profile profile) {
        if (!(pixelsPerTick > 0) || !Double.isFinite(pixelsPerTick) || !(halfWidth >= 0)
            || !Double.isFinite(halfWidth) || lifetimeTicks < 1) {
            throw new IllegalArgumentException("Invalid projectile speed, hull, or lifetime");
        }
        this.position = Objects.requireNonNull(start, "projectile start");
        this.direction = Objects.requireNonNull(direction, "projectile direction");
        this.speed = pixelsPerTick;
        this.halfWidth = halfWidth;
        this.remainingTicks = lifetimeTicks;
        this.shooter = Objects.requireNonNull(shooter, "shooter");
        this.profile = Objects.requireNonNull(profile, "damage profile");
    }

    public Status status() { return status; }

    /** Resolves the earliest contact. A wall wins ties with a hurtbox. */
    public Step step(Iterable<Bounds> solids, Iterable<Target> targets) {
        if (status != Status.FLYING) return new Step(position, position, status, null);
        Point from = position;
        double wallAt = Double.POSITIVE_INFINITY;
        for (Bounds wall : solids) wallAt = Math.min(wallAt, entry(wall));
        double hitAt = Double.POSITIVE_INFINITY;
        Target victim = null;
        for (Target candidate : targets) {
            if (!HitDetection.eligible(shooter, candidate)) continue;
            double distance = entry(candidate.hurtbox());
            if (distance < wallAt && (distance < hitAt
                || (distance == hitAt && victim != null && candidate.id() < victim.id()))) {
                hitAt = distance;
                victim = candidate;
            }
        }

        Hit hit = null;
        if (victim != null) {
            position = translated(hitAt);
            status = Status.TARGET;
            var breakdown = DamageFormula.breakdown(profile, shooter.attributes(), victim.defense());
            if (breakdown.damage() > 0) hit = HitDetection.applyDamage(victim, breakdown);
        } else if (wallAt <= speed) {
            position = translated(wallAt);
            status = Status.WALL;
        } else {
            position = translated(speed);
            if (--remainingTicks == 0) status = Status.EXPIRED;
        }
        return new Step(from, position, status, hit);
    }

    private double entry(Bounds bounds) {
        // Expanding a rectangle by the projectile's half-width is equivalent to sweeping its square hull.
        var hull = new Bounds(bounds.left() - halfWidth, bounds.bottom() - halfWidth,
            bounds.width() + 2 * halfWidth, bounds.height() + 2 * halfWidth);
        return SolidOcclusion.entryDistance(position.x(), position.y(), direction.x(), direction.y(), speed, hull);
    }

    private Point translated(double distance) {
        return new Point(position.x() + direction.x() * distance, position.y() + direction.y() * distance);
    }
}

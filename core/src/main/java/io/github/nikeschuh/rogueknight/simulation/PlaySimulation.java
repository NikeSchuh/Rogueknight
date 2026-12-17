package io.github.nikeschuh.rogueknight.simulation;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.world.FootCollision;

import java.util.function.LongConsumer;

/** Bare movement used by the play scaffold, independent of input and rendering APIs. */
public final class PlaySimulation {
    private final FixedStepClock clock = new FixedStepClock();
    @FunctionalInterface
    public interface MovementObserver {
        void afterStep(WalkDirection direction, boolean moved);
    }

    public record Motion(double dx, double dy) {}
    @FunctionalInterface
    public interface MotionOverride {
        /** Null uses normal walking; otherwise the supplied per-tick displacement also sweeps colliders. */
        Motion displacement();
    }

    private final FootCollision collision;
    private final CombatAttributes attributes;
    private final MovementObserver movementObserver;
    private final MotionOverride motionOverride;
    private double x;
    private double y;
    private double previousX;
    private double previousY;
    private long ticks;
    private boolean walked;

    public PlaySimulation() {
        this(null, 0, 0);
    }

    public PlaySimulation(FootCollision collision, double x, double y) {
        this(collision, x, y, (direction, moved) -> {});
    }

    public PlaySimulation(FootCollision collision, double x, double y, MovementObserver movementObserver) {
        this(collision, x, y, movementObserver, CombatAttributes.forRowan());
    }

    public PlaySimulation(FootCollision collision, double x, double y, MovementObserver movementObserver,
                          CombatAttributes attributes) {
        this(collision, x, y, movementObserver, attributes, () -> null);
    }

    public PlaySimulation(FootCollision collision, double x, double y, MovementObserver movementObserver,
                          CombatAttributes attributes, MotionOverride motionOverride) {
        if (collision != null && !collision.canStand(x, y)) {
            throw new IllegalArgumentException("Player footprint does not fit at spawn (" + x + ", " + y + ")");
        }
        this.collision = collision;
        this.attributes = java.util.Objects.requireNonNull(attributes);
        this.movementObserver = java.util.Objects.requireNonNull(movementObserver);
        this.motionOverride = java.util.Objects.requireNonNull(motionOverride);
        previousX = this.x = x;
        previousY = this.y = y;
    }

    public void advance(long elapsedNanos, int directionX, int directionY) {
        var direction = WalkDirection.fromAxes(directionX, directionY);
        clock.advance(elapsedNanos, () -> step(direction));
    }

    /** Development-only timing hook; normal frames use the unmeasured overload. */
    public void advanceMeasured(long elapsedNanos, int directionX, int directionY, LongConsumer tickTime) {
        var direction = WalkDirection.fromAxes(directionX, directionY);
        clock.advance(elapsedNanos, () -> {
            long start = System.nanoTime();
            step(direction);
            tickTime.accept(System.nanoTime() - start);
        });
    }

    /** Advances exactly one simulation tick, independent of the draw clock. */
    public void step(int directionX, int directionY) {
        step(WalkDirection.fromAxes(directionX, directionY));
    }

    private void step(WalkDirection direction) {
        var motion = motionOverride.displacement();
        if (motion != null) {
            move(motion.dx(), motion.dy());
        } else {
            double speed = DerivedCombatStats.moveSpeedFor(attributes.value(CombatAttributes.Attribute.AGILITY))
                / FixedStepClock.TICKS_PER_SECOND;
            move(direction.unitX() * speed, direction.unitY() * speed);
        }
        boolean displaced = x != previousX || y != previousY;
        walked = motion == null && displaced;
        movementObserver.afterStep(direction, displaced);
    }

    private void move(double dx, double dy) {
        previousX = x;
        previousY = y;
        if (collision == null) {
            x += dx;
            y += dy;
        } else {
            var resolved = collision.move(x, y, dx, dy);
            x = resolved.x();
            y = resolved.y();
        }
        ticks++;
    }

    public boolean walked() { return walked; }

    public double x() { return x; }
    public double y() { return y; }
    public long ticks() { return ticks; }
    public double drawX() { return previousX + (x - previousX) * clock.interpolation(); }
    public double drawY() { return previousY + (y - previousY) * clock.interpolation(); }
}

package io.github.nikeschuh.rogueknight.simulation;

/** Bare movement used by the play scaffold, independent of input and rendering APIs. */
public final class PlaySimulation {
    private static final double SPEED_PER_TICK = 96.0 / FixedStepClock.TICKS_PER_SECOND;
    private final FixedStepClock clock = new FixedStepClock();
    private double x;
    private double y;
    private double previousX;
    private double previousY;
    private long ticks;

    public void advance(long elapsedNanos, int directionX, int directionY) {
        var direction = WalkDirection.fromAxes(directionX, directionY);
        clock.advance(elapsedNanos, () -> step(direction));
    }

    /** Advances exactly one simulation tick, independent of the draw clock. */
    public void step(int directionX, int directionY) {
        step(WalkDirection.fromAxes(directionX, directionY));
    }

    private void step(WalkDirection direction) {
        move(direction.unitX() * SPEED_PER_TICK, direction.unitY() * SPEED_PER_TICK);
    }

    private void move(double dx, double dy) {
        previousX = x;
        previousY = y;
        x += dx;
        y += dy;
        ticks++;
    }

    public double x() { return x; }
    public double y() { return y; }
    public long ticks() { return ticks; }
    public double drawX() { return previousX + (x - previousX) * clock.interpolation(); }
    public double drawY() { return previousY + (y - previousY) * clock.interpolation(); }
}

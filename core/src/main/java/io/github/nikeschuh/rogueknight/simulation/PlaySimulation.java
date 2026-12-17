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
        clock.advance(elapsedNanos, () -> step(directionX, directionY));
    }

    /** Advances exactly one simulation tick, independent of the draw clock. */
    public void step(int directionX, int directionY) {
        if (Math.abs((long) directionX) > 1 || Math.abs((long) directionY) > 1) {
            throw new IllegalArgumentException("Movement directions must be -1, 0, or 1");
        }
        double length = Math.hypot(directionX, directionY);
        double stride = length == 0 ? 0 : SPEED_PER_TICK / length;
        move(directionX * stride, directionY * stride);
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

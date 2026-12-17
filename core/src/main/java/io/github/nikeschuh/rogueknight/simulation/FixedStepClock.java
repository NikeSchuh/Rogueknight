package io.github.nikeschuh.rogueknight.simulation;

/** Converts elapsed real time into fixed ticks, retaining only the fractional remainder. */
public final class FixedStepClock {
    public static final int TICKS_PER_SECOND = 60;
    public static final int MAX_TICKS_PER_FRAME = 5;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    // One nanosecond adds 60 units; one tick costs a billion units.
    private long remainder;

    public int advance(long elapsedNanos, Runnable tick) {
        if (elapsedNanos < 0) throw new IllegalArgumentException("Elapsed time must not be negative");
        long units = remainder + elapsedNanos % NANOS_PER_SECOND * TICKS_PER_SECOND;
        long due = elapsedNanos / NANOS_PER_SECOND * TICKS_PER_SECOND + units / NANOS_PER_SECOND;
        remainder = units % NANOS_PER_SECOND;
        int executed = (int) Math.min(due, MAX_TICKS_PER_FRAME);
        for (int i = 0; i < executed; i++) tick.run();
        return executed;
    }

    /** Fraction between the previous and current simulation poses for drawing only. */
    public double interpolation() {
        return remainder / (double) NANOS_PER_SECOND;
    }
}

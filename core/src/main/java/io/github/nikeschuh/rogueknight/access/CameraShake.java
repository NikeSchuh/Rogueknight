package io.github.nikeschuh.rogueknight.access;

/** Purely visual, fixed-tick camera nudge. Never affects collision or random streams. */
public final class CameraShake {
    public record Offset(int x, int y) {}
    private static final Offset REST = new Offset(0, 0);
    private static final int TICKS = 11;
    private long started = -TICKS;

    public void kick(long tick) { started = tick; }
    public void clear() { started = -TICKS; }
    public Offset offset(long tick, float strength) {
        long age = tick - started;
        if (strength <= 0 || age < 0 || age >= TICKS) return REST;
        double amplitude = 5 * Math.min(1, strength) * (1 - age / (double) TICKS);
        return new Offset((int) Math.round(Math.cos(age * 1.62) * amplitude),
            (int) Math.round(Math.sin(age * 1.26 + .95) * amplitude * .65));
    }
}

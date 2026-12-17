package io.github.nikeschuh.rogueknight.access;

/** Purely visual, fixed-tick camera impulse. Never affects collision or random streams. */
public final class CameraShake {
    public record Offset(int x, int y) {}
    private record Impulse(long started, double x, double y, int pixels) {}

    private static final Offset REST = new Offset(0, 0);
    private static final int TICKS = 11;
    private static final int HEAVY_DAMAGE = 8;
    private static final int MAX_IMPULSE_DAMAGE = 12;
    private Impulse impulse;

    /** A default eastward cue for callers without impact data. */
    public void kick(long tick) { start(tick, 1, 0, 5); }

    /** Heavy committed damage kicks away from its source; weak or blocked hits do not restart it. */
    public boolean kickHeavy(long tick, int healthLost, boolean majorKnockout, double awayX, double awayY) {
        if (healthLost <= 0 || !majorKnockout && healthLost < HEAVY_DAMAGE) return false;
        double length = Math.hypot(awayX, awayY);
        boolean hasDirection = Double.isFinite(length) && length > 0;
        return start(tick, hasDirection ? awayX / length : 1, hasDirection ? awayY / length : 0,
            majorKnockout || healthLost >= MAX_IMPULSE_DAMAGE ? 5 : 4);
    }

    private boolean start(long tick, double x, double y, int pixels) {
        if (impulse != null && (tick < impulse.started || tick == impulse.started && pixels <= impulse.pixels)) return false;
        impulse = new Impulse(tick, x, y, pixels);
        return true;
    }

    public void clear() { impulse = null; }

    public Offset offset(long tick, float strength) {
        var active = impulse;
        if (active == null || !(strength > 0) || tick < active.started) return REST;
        long age = tick - active.started;
        if (age < 0 || age >= TICKS) return REST;
        double amplitude = active.pixels * Math.min(1, strength) * (1 - age / (double) TICKS);
        double forward = Math.cos(age * 1.62) * amplitude;
        double sideways = Math.sin(age * 1.26) * amplitude * .65;
        return new Offset((int) Math.round(active.x * forward - active.y * sideways),
            (int) Math.round(active.y * forward + active.x * sideways));
    }
}

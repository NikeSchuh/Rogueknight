package io.github.nikeschuh.rogueknight.combat;

/** Fixed-tick poise meter. Hits cannot refresh a stun or build during the recovery grace. */
public final class StaggerMeter {
    public static final int STUN_TICKS = 15;
    public static final int GRACE_TICKS = 24;
    private static final int THRESHOLD = 20 * 100;
    private static final int DECAY_DELAY = 30;
    private static final int DECAY_PER_TICK = 40;

    private int buildup;
    private int decayWait;
    private int stunRemaining;
    private int graceRemaining;

    /** Returns true only on the impact that starts a new stun. */
    public boolean impact(int strength, int resistancePercent) {
        if (strength < 0 || resistancePercent < 0 || resistancePercent > 100) {
            throw new IllegalArgumentException("Invalid stagger impact or resistance");
        }
        if (strength == 0 || resistancePercent == 100 || stunned() || inGrace()) return false;
        long total = buildup + (long) strength * (100 - resistancePercent);
        if (total >= THRESHOLD) {
            buildup = 0;
            decayWait = 0;
            stunRemaining = STUN_TICKS;
            return true;
        }
        buildup = (int) total;
        decayWait = DECAY_DELAY;
        return false;
    }

    /** Advance once per simulation tick, before resolving new impacts on that tick. */
    public void step() {
        if (stunRemaining > 0) {
            if (--stunRemaining == 0) graceRemaining = GRACE_TICKS;
        } else if (graceRemaining > 0) {
            graceRemaining--;
        } else if (decayWait > 0) {
            decayWait--;
        } else {
            buildup = Math.max(0, buildup - DECAY_PER_TICK);
        }
    }

    public boolean stunned() { return stunRemaining > 0; }
    public boolean inGrace() { return graceRemaining > 0; }
    public int stunRemaining() { return stunRemaining; }
    public int graceRemaining() { return graceRemaining; }
    public double buildupPoints() { return buildup / 100.0; }

    public void reset() {
        buildup = decayWait = stunRemaining = graceRemaining = 0;
    }
}

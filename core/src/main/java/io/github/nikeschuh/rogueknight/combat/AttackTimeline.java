package io.github.nikeschuh.rogueknight.combat;

/** Tracks one tell, strike, and recovery sequence in simulation time. */
public final class AttackTimeline {
    public enum Phase {
        TELL, STRIKE, RECOVER, COMPLETE
    }

    private final int strikeStartMs;
    private final int recoverStartMs;
    private final int endMs;
    private int elapsedMs;

    public AttackTimeline(int tellMs, int strikeMs, int recoverMs) {
        if (tellMs <= 0 || strikeMs <= 0 || recoverMs <= 0) {
            throw new IllegalArgumentException("Attack phases need positive durations");
        }
        strikeStartMs = tellMs;
        recoverStartMs = Math.addExact(tellMs, strikeMs);
        endMs = Math.addExact(recoverStartMs, recoverMs);
    }

    /** Returns true once, when this step enters or crosses the strike frame. */
    public boolean advance(int deltaMs) {
        if (deltaMs < 0) {
            throw new IllegalArgumentException("Time cannot move backwards");
        }
        int previousMs = elapsedMs;
        elapsedMs += Math.min(deltaMs, endMs - elapsedMs);
        return previousMs < strikeStartMs && elapsedMs >= strikeStartMs;
    }

    public Phase phase() {
        if (elapsedMs < strikeStartMs) return Phase.TELL;
        if (elapsedMs < recoverStartMs) return Phase.STRIKE;
        if (elapsedMs < endMs) return Phase.RECOVER;
        return Phase.COMPLETE;
    }
}

package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Fixed-tick attack state. Contact happens on entry to active; recovery blocks voluntary actions. */
public final class AttackState {
    public enum Phase { READY, STARTUP, ACTIVE, RECOVERY }

    public record Timing(int startupTicks, int activeTicks, int recoveryTicks) {
        public Timing {
            if (startupTicks < 1 || activeTicks < 1 || recoveryTicks < 1) {
                throw new IllegalArgumentException("Every attack phase needs at least one tick");
            }
            if ((long) startupTicks + activeTicks + recoveryTicks > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Attack timing is too long");
            }
        }

        /** Round cumulative boundaries up, retaining at least one tick per phase. */
        public static Timing fromMillis(int startupMs, int activeMs, int recoveryMs) {
            if (startupMs < 1 || activeMs < 1 || recoveryMs < 1) {
                throw new IllegalArgumentException("Every authored phase needs a positive duration");
            }
            long activeEndMs = (long) startupMs + activeMs;
            int first = Math.toIntExact(ticksAt(startupMs));
            int second = Math.toIntExact(Math.max(first + 1L, ticksAt(activeEndMs)));
            int end = Math.toIntExact(Math.max(second + 1L, ticksAt(activeEndMs + recoveryMs)));
            return new Timing(first, second - first, end - second);
        }

        private static long ticksAt(long millis) {
            return (millis * FixedStepClock.TICKS_PER_SECOND + 999) / 1000;
        }

        private int recoveryStart() { return startupTicks + activeTicks; }
        private int end() { return recoveryStart() + recoveryTicks; }
    }

    private final Set<Long> hitTargets = new HashSet<>();
    private Timing timing;
    private int tick;

    public Phase phase() {
        if (timing == null) return Phase.READY;
        if (tick < timing.startupTicks()) return Phase.STARTUP;
        if (tick < timing.recoveryStart()) return Phase.ACTIVE;
        return Phase.RECOVERY;
    }

    public boolean start(Timing newTiming) {
        if (phase() != Phase.READY) return false;
        timing = Objects.requireNonNull(newTiming, "attack timing");
        tick = 0;
        return true;
    }

    public int ticksUntilContact() {
        return phase() == Phase.STARTUP ? timing.startupTicks() - tick : 0;
    }

    public float remainingFraction() {
        return timing == null ? 0f : (timing.end() - tick) / (float) timing.end();
    }

    public boolean canCancel() { return phase() == Phase.STARTUP; }

    /** Voluntary cancellation is only legal before contact. */
    public boolean cancelBeforeContact() {
        if (!canCancel()) return false;
        reset();
        return true;
    }

    /** Returns true exactly once, on the tick entering the active phase. */
    public boolean step() {
        if (timing == null) return false;
        tick++;
        boolean contact = tick == timing.startupTicks();
        if (tick == timing.end()) reset();
        return contact;
    }

    boolean hasHit(long targetId) { return hitTargets.contains(targetId); }

    boolean claimHit(long targetId) {
        return phase() == Phase.ACTIVE && hitTargets.add(targetId);
    }

    /** Forced interruption for lifecycle resets and reactions, not a voluntary cancel. */
    public void reset() {
        timing = null;
        tick = 0;
        hitTargets.clear();
    }
}

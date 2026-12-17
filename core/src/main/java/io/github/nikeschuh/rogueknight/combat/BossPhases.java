package io.github.nikeschuh.rogueknight.combat;

import java.util.ArrayList;
import java.util.List;

/** Tracks one boss encounter. Feed it post-hit health in combat resolution order. */
public final class BossPhases {
    public sealed interface Event permits PhaseEntered, Cleared { long bossId(); }
    public record PhaseEntered(long bossId, int phase, int thresholdPercent) implements Event {}
    public record Cleared(long bossId) implements Event {}

    private final long bossId;
    private final int maximumHealth;
    private final List<Integer> thresholds;
    private int crossed;
    private boolean cleared;

    public BossPhases(long bossId, int maximumHealth, List<Integer> descendingThresholds) {
        if (maximumHealth <= 0) throw new IllegalArgumentException("Boss health must be positive");
        this.bossId = bossId;
        this.maximumHealth = maximumHealth;
        thresholds = List.copyOf(descendingThresholds);
        int previous = 100;
        for (int threshold : thresholds) {
            if (threshold <= 0 || threshold >= previous) {
                throw new IllegalArgumentException("Boss thresholds must be strictly descending, between 0 and 100");
            }
            previous = threshold;
        }
    }

    public int phase() { return crossed + 1; }
    public boolean cleared() { return cleared; }

    /** Emits crossed phases in order. A lethal hit clears immediately instead of opening new phases. */
    public List<Event> observeHealth(int currentHealth) {
        if (currentHealth < 0 || currentHealth > maximumHealth) {
            throw new IllegalArgumentException("Boss health outside its configured range");
        }
        if (cleared) return List.of();
        if (currentHealth == 0) {
            cleared = true;
            return List.of(new Cleared(bossId));
        }
        var events = new ArrayList<Event>();
        while (crossed < thresholds.size()) {
            int threshold = thresholds.get(crossed);
            if ((long) currentHealth * 100 > (long) maximumHealth * threshold) break;
            crossed++;
            events.add(new PhaseEntered(bossId, phase(), threshold));
        }
        return List.copyOf(events);
    }
}

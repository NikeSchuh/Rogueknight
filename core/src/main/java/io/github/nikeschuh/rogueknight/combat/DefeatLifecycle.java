package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Attempt-local defeat state and run-owned reward totals. */
public final class DefeatLifecycle {
    public static final int ENEMY_DESPAWN_TICKS = 24;
    public enum Disposition { ENEMY, PLAYER }

    public sealed interface Event permits Defeated, RewardGranted, Despawned {}
    public record Defeated(long targetId, long creditedActorId) implements Event {}
    /** One kill credit, distinct from future item/XP rewards. */
    public record RewardGranted(long targetId, long creditedActorId) implements Event {}
    public record Despawned(long targetId) implements Event {}

    private final Set<Long> defeated = new HashSet<>();
    private final Set<Long> rewarded = new HashSet<>();
    private final Set<Long> despawned = new HashSet<>();
    private final Map<Long, Long> despawnAt = new LinkedHashMap<>();
    private final Map<Long, Integer> kills = new HashMap<>();
    private final List<Event> events = new ArrayList<>();
    private long tick;

    /** Only the first authoritative lethal result for this runtime actor can issue events or rewards. */
    public boolean observe(long creditedActorId, Hit hit, Disposition disposition) {
        return observe(creditedActorId, hit, disposition, () -> true);
    }

    public boolean observe(long creditedActorId, Hit hit, Disposition disposition,
                           java.util.function.BooleanSupplier unclaimedReward) {
        Objects.requireNonNull(disposition, "defeat disposition");
        if (!hit.defeated() || !defeated.add(hit.targetId())) return false;
        events.add(new Defeated(hit.targetId(), creditedActorId));
        if (disposition == Disposition.ENEMY) {
            if (rewarded.add(hit.targetId()) && unclaimedReward.getAsBoolean()) {
                kills.merge(creditedActorId, 1, Integer::sum);
                events.add(new RewardGranted(hit.targetId(), creditedActorId));
            }
            despawnAt.put(hit.targetId(), tick + ENEMY_DESPAWN_TICKS);
        }
        return true;
    }

    /** Advance at the start of each simulation tick, before observing new hits on that tick. */
    public void step() {
        tick++;
        var due = despawnAt.entrySet().iterator();
        while (due.hasNext()) {
            var next = due.next();
            if (next.getValue() <= tick) {
                despawned.add(next.getKey());
                events.add(new Despawned(next.getKey()));
                due.remove();
            }
        }
    }

    public void resetAttempt() {
        defeated.clear();
        despawned.clear();
        despawnAt.clear();
        events.clear();
        tick = 0;
    }

    public int kills(long actorId) { return kills.getOrDefault(actorId, 0); }
    public boolean defeated(long targetId) { return defeated.contains(targetId); }
    public boolean despawned(long targetId) { return despawned.contains(targetId); }

    public List<Event> drainEvents() {
        if (events.isEmpty()) return List.of();
        var result = List.copyOf(events);
        events.clear();
        return result;
    }
}

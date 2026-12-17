package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/** A fixed-tick floor effect. Consumers decide what entry and pulses do. */
public final class TimedFloorZone {
    public record Occupant(long id, Point feet) {
        public Occupant { Objects.requireNonNull(feet, "feet"); }
    }

    public sealed interface Event permits Entry, Pulse, Expiry {
        int tick();
    }
    public record Entry(int tick, long actorId) implements Event {}
    /** Includes only actors present on this tick, sorted by ID. May be empty. */
    public record Pulse(int tick, List<Long> actorIds) implements Event {
        public Pulse { actorIds = List.copyOf(actorIds); }
    }
    public record Expiry(int tick) implements Event {}

    private final GroundFootprint footprint;
    private final int durationTicks;
    private final int pulseIntervalTicks;
    private Set<Long> previous = Set.of();
    private int age;

    public TimedFloorZone(GroundFootprint footprint, int durationTicks, int pulseIntervalTicks) {
        this.footprint = Objects.requireNonNull(footprint, "footprint");
        if (durationTicks <= 0 || pulseIntervalTicks <= 0) {
            throw new IllegalArgumentException("Floor zone timings must be positive");
        }
        this.durationTicks = durationTicks;
        this.pulseIntervalTicks = pulseIntervalTicks;
    }

    public GroundFootprint footprint() { return footprint; }
    public boolean expired() { return age == durationTicks; }

    /** At expiry no entry or pulse occurs, even when a pulse would otherwise be due. */
    public int ticksUntilCue() {
        return Math.min(durationTicks - age, pulseIntervalTicks - age % pulseIntervalTicks);
    }

    public List<Event> step(Iterable<Occupant> actors) {
        if (expired()) return List.of();
        if (++age == durationTicks) {
            previous = Set.of();
            return List.of(new Expiry(age));
        }
        var inside = new TreeSet<Long>();
        for (var actor : actors) {
            if (footprint.contains(actor.feet().x(), actor.feet().y())) inside.add(actor.id());
        }
        var events = new ArrayList<Event>();
        for (long id : inside) if (!previous.contains(id)) events.add(new Entry(age, id));
        if (age % pulseIntervalTicks == 0) events.add(new Pulse(age, List.copyOf(inside)));
        previous = inside;
        return List.copyOf(events);
    }
}

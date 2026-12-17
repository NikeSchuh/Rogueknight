package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.TimedFloorZone.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class TimedFloorZoneTest {
    private static final Occupant STAYS = new Occupant(2, new Point(2, 0));
    private static final Occupant INSIDE = new Occupant(1, new Point(0, 0));
    private static final Occupant OUTSIDE = new Occupant(1, new Point(20, 0));

    private static TimedFloorZone zone(int duration, int interval) {
        return new TimedFloorZone(new GroundFootprint.Circle(new Point(0, 0), 5), duration, interval);
    }

    @Test
    void actorLeavingBeforePulseIsNotIncludedButRemainingActorIs() {
        var zone = zone(8, 3);
        assertEquals(List.of(new Entry(1, 1), new Entry(1, 2)), zone.step(List.of(STAYS, INSIDE)));
        assertEquals(List.of(), zone.step(List.of(OUTSIDE, STAYS)));
        assertEquals(List.of(new Pulse(3, List.of(2L))), zone.step(List.of(STAYS, OUTSIDE)));
    }

    @Test
    void reentryAndSameTickPulseAreOrderedAndDuplicateActorsCountOnce() {
        var zone = zone(5, 3);
        assertEquals(List.of(new Entry(1, 1)), zone.step(List.of(INSIDE)));
        assertEquals(List.of(), zone.step(List.of()));
        assertEquals(List.of(new Entry(3, 1), new Pulse(3, List.of(1L))), zone.step(List.of(INSIDE, INSIDE)));
    }

    @Test
    void emptyPulseStillFiresAndExpiryWinsThenIsNeverRepeated() {
        var zone = zone(4, 2);
        assertEquals(2, zone.ticksUntilCue());
        assertEquals(List.of(), zone.step(List.of()));
        assertEquals(List.of(new Pulse(2, List.of())), zone.step(List.of()));
        assertEquals(List.of(), zone.step(List.of()));
        assertEquals(1, zone.ticksUntilCue());
        assertEquals(List.of(new Expiry(4)), zone.step(List.of(INSIDE)));
        assertTrue(zone.expired());
        assertEquals(0, zone.ticksUntilCue());
        assertEquals(List.of(), zone.step(List.of(INSIDE)));
    }
}

package io.github.nikeschuh.rogueknight.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class InteractionTargetingTest {
    private static final InteractionTargeting.Target DOOR = new InteractionTargeting.Target(
        "door", "Inspect door", new RoomMap.Box(240, 16, 16, 16));
    private static final InteractionTargeting.Target BRAZIER = new InteractionTargeting.Target(
        "brazier", "Inspect brazier", new RoomMap.Box(176, 64, 16, 16));

    @Test
    void turningInPlaceChangesTheSinglePrompt() {
        var targets = List.of(DOOR, BRAZIER);
        assertEquals("Inspect door", InteractionTargeting.select(targets, 224, 64, 0, -1).orElseThrow().prompt());
        assertEquals("Inspect brazier", InteractionTargeting.select(targets, 224, 64, -1, 0).orElseThrow().prompt());
        assertTrue(InteractionTargeting.select(targets, 224, 64, 0, 1).isEmpty());
    }

    @Test
    void ignoresDistantObjectsAndResolvesExactTiesByStableId() {
        assertTrue(InteractionTargeting.select(List.of(DOOR), 224, 200, 0, -1).isEmpty());
        var copy = new InteractionTargeting.Target("a-door", "Other door", DOOR.bounds());
        assertEquals(copy, InteractionTargeting.select(List.of(DOOR, copy), 224, 64, 0, -1).orElseThrow());
        assertEquals(copy, InteractionTargeting.select(List.of(copy, DOOR), 224, 64, 0, -1).orElseThrow());
    }
}

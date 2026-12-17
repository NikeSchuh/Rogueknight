package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Player;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Tile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class SaveCodecTest {
    @TempDir Path temp;

    @Test
    void minimalFixtureRoundTripsAllSectionsThroughUtf8() throws IOException {
        var entry = id("room/ashwick-entry");
        var yard = id("room/ashwick-courtyard");
        var expected = new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, Long.MIN_VALUE, new Shrine(entry, id("shrine/lantern-shrine")),
            new Player(yard, 192.25, 224, ActorFacing.EAST, CombatAttributes.ROWAN_BASE, 92, 55, 77, 2),
            Map.of(id("slot/weapon"), id("item/starter-sword")),
            Map.of(id("flag/watch-cleared"), true, id("flag/east-gate-open"), false),
            Set.of(id("fact/bellguard-windup")), Map.of(entry, Set.of(new Tile(14, 4)),
                yard, Set.of(new Tile(12, 14), new Tile(12, 13))));
        var snapshot = SaveCodec.decode(fixture());
        assertEquals(expected, snapshot);
        var file = temp.resolve("round-trip.json");
        var canonical = SaveCodec.encode(snapshot);
        Files.writeString(file, canonical, StandardCharsets.UTF_8);
        var restored = SaveCodec.decode(Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(expected, restored);
        assertEquals(canonical, SaveCodec.encode(restored));
    }

    @Test
    void newSnapshotHasNoDiscoveriesAndDeepCopiesExploration() {
        var room = id("room/ashwick-entry");
        var visited = new HashSet<Tile>();
        var player = new Player(room, 224, 64, ActorFacing.SOUTH, CombatAttributes.ROWAN_BASE, 100, 60, 100, 3);
        var save = new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, Long.MAX_VALUE, new Shrine(room, id("shrine/lantern-shrine")),
            player, Map.of(), Map.of(), Set.of(), Map.of(room, visited));
        visited.add(new Tile(44, 44));
        assertEquals(Set.of(), save.exploration().get(room));
        assertEquals(Set.of(), save.discoveredFacts());
        assertEquals(save, SaveCodec.decode(SaveCodec.encode(save)));
    }

    @Test
    void unsupportedVersionsInvalidCoordinatesAndDuplicateFlagsAreNotSilentlyAccepted() throws IOException {
        var fixture = fixture();
        assertTrue(assertThrows(IllegalArgumentException.class,
            () -> SaveCodec.decode(fixture.replace("\"version\": 1", "\"version\": 99"))).getMessage().contains("version"));
        assertTrue(assertThrows(IllegalArgumentException.class,
            () -> SaveCodec.decode(fixture.replace("192.25", "-1"))).getMessage().contains("player.x"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> SaveCodec.decode(
            fixture.replace("\"rogueknight:flag/watch-cleared\": true",
                "\"rogueknight:flag/watch-cleared\": true, \"rogueknight:flag/watch-cleared\": false")))
            .getMessage().contains("duplicate ID"));
    }

    private String fixture() throws IOException {
        try (var in = getClass().getResourceAsStream("/saves/minimal-v1.json")) {
            assertNotNull(in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private ContentId id(String path) { return new ContentId("rogueknight:" + path); }
}

package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class EncounterSpawnsTest {
    private static final String WATCH = "rogueknight:encounter/ashwick-watch";
    private static final ContentId ROOM = new ContentId("rogueknight:room/ashwick-courtyard");

    @Test
    void sameSeedAndMarkersRepeatEvenIfTiledObjectOrderChanges() {
        var a = room(false, WATCH, 2);
        var b = room(true, WATCH, 2);
        var content = ContentLoader.loadBundled();
        var first = EncounterSpawns.plan(a, ROOM, a.player(), 4242, content);
        assertEquals(2, first.size());
        assertEquals(first, EncounterSpawns.plan(a, ROOM, a.player(), 4242, content));
        assertEquals(first, EncounterSpawns.plan(b, ROOM, b.player(), 4242, content));
        assertEquals(2, first.stream().map(p -> p.enemy().id()).distinct().count());
        assertTrue(java.util.stream.LongStream.range(0, 20).anyMatch(seed ->
            !first.equals(EncounterSpawns.plan(a, ROOM, a.player(), seed, content))));
    }

    @Test
    void arrivalRadiusWallsAndCapAreEnforcedAgainstThisArrival() {
        var room = room(false, WATCH, 1);
        var content = ContentLoader.loadBundled();
        var first = EncounterSpawns.plan(room, ROOM, room.player(), 99, content);
        assertEquals(1, first.size());
        var changedArrival = first.get(0).marker().feet();
        var candidates = EncounterSpawns.plan(room, ROOM, changedArrival, 99, content);
        assertEquals(1, candidates.size());
        assertNotEquals(first.get(0).marker().name(), candidates.get(0).marker().name());
        assertFalse(List.of("near", "in-wall").contains(first.get(0).marker().name()));
        var zero = room(false, WATCH, 0);
        assertTrue(EncounterSpawns.plan(zero, ROOM, zero.player(), 99, content).isEmpty());
    }

    @Test
    void unknownGroupNamesTheMapAndMarker() {
        var room = room(false, "rogueknight:encounter/not-found", 2);
        var failure = assertThrows(IllegalArgumentException.class,
            () -> EncounterSpawns.validate(room, ContentLoader.loadBundled()));
        assertTrue(failure.getMessage().contains("seed-fixture.tmx"));
        assertTrue(failure.getMessage().contains("near"));
        assertTrue(failure.getMessage().contains("not-found"));
    }

    @Test
    void conditionalMarkerParticipatesOnlyForItsExactOutcome() {
        var room = room(false, WATCH, 2, "rogueknight:choice/ashwick-brazier/tend");
        var tend = new ContentId("rogueknight:choice/ashwick-brazier/tend");
        var bank = new ContentId("rogueknight:choice/ashwick-brazier/bank");
        var content = ContentLoader.loadBundled();
        var seeds = java.util.stream.LongStream.range(0, 30).toArray();
        boolean included = false;
        for (long seed : seeds) {
            assertFalse(EncounterSpawns.plan(room, ROOM, room.player(), seed, content, bank::equals)
                .stream().anyMatch(placement -> placement.marker().name().equals("far")));
            included |= EncounterSpawns.plan(room, ROOM, room.player(), seed, content, tend::equals)
                .stream().anyMatch(placement -> placement.marker().name().equals("far"));
        }
        assertTrue(included);
    }

    private RoomMap room(boolean reversed, String group, int cap) {
        return room(reversed, group, cap, null);
    }

    private RoomMap room(boolean reversed, String group, int cap, String required) {
        var map = new TiledMap();
        map.getProperties().put("enemyCap", cap);
        map.getProperties().put("safeArrivalRadius", 32);
        for (String name : List.of("ground", "walls", "overheads")) {
            var layer = new TiledMapTileLayer(16, 16, 16, 16);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var collision = new MapLayer();
        collision.setName("collision");
        collision.getObjects().add(new RectangleMapObject(110, 110, 20, 20));
        map.getLayers().add(collision);
        var spawns = new MapLayer();
        spawns.setName("spawns");
        var markers = new ArrayList<>(List.of(marker("player", 30, 30, null),
            marker("near", 62, 30, group), marker("in-wall", 120, 120, group),
            marker("north", 52, 144, group), marker("east", 142, 56, group), marker("far", 188, 180, group)));
        if (reversed) Collections.reverse(markers);
        if (required != null) markers.stream().filter(marker -> marker.getName().equals("far")).findFirst().orElseThrow()
            .getProperties().put("requiresOutcome", required);
        markers.forEach(spawns.getObjects()::add);
        map.getLayers().add(spawns);
        return new RoomMap("seed-fixture.tmx", map);
    }

    private RectangleMapObject marker(String name, float x, float y, String group) {
        var marker = new RectangleMapObject(x - 4, y - 4, 8, 8);
        marker.setName(name);
        if (group != null) marker.getProperties().put("encounter", group);
        return marker;
    }
}

package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;

import java.util.Map;

import static io.github.nikeschuh.rogueknight.world.RoomTravel.COURTYARD;
import static io.github.nikeschuh.rogueknight.world.RoomTravel.ENTRY;
import static org.junit.jupiter.api.Assertions.*;

final class RoomTravelTest {
    @Test
    void roundTripUsesNamedSpawnsAndRequiresLeavingArrivalArea() {
        var rooms = Map.of(ENTRY, room("door", COURTYARD, "from-entry", "gate", "from-courtyard"),
            COURTYARD, room("gate", ENTRY, "from-courtyard", "door", "from-entry"));
        RoomTravel.verifyLinks(rooms);
        var travel = new RoomTravel(rooms, ENTRY);
        assertEquals(new RoomTravel.Arrival(COURTYARD, rooms.get(COURTYARD).spawns().get("from-entry")),
            travel.enter("door").orElseThrow());
        var spawn = travel.room().spawns().get("from-entry");
        assertTrue(travel.enter("gate").isEmpty());
        travel.updatePosition(spawn.x() + 24, spawn.y());
        assertTrue(travel.enter("gate").isEmpty());
        travel.updatePosition(spawn.x() + 25, spawn.y());
        assertEquals(new RoomTravel.Arrival(ENTRY, rooms.get(ENTRY).spawns().get("from-courtyard")),
            travel.enter("gate").orElseThrow());
        assertTrue(travel.enter("door").isEmpty());
    }

    @Test
    void missingNamedArrivalIsRejected() {
        var rooms = Map.of(ENTRY, room("door", COURTYARD, "typo", "gate", "from-courtyard"),
            COURTYARD, room("gate", ENTRY, "from-courtyard", "door", "from-entry"));
        var error = assertThrows(IllegalArgumentException.class, () -> RoomTravel.verifyLinks(rooms));
        assertTrue(error.getMessage().contains("door 'door': unknown spawn 'typo'"));
    }

    @Test
    void deathReturnsToTheSavedShrineAndClearsDoorLock() {
        var rooms = Map.of(ENTRY, room("door", COURTYARD, "from-entry", "gate", "from-courtyard"),
            COURTYARD, room("gate", ENTRY, "from-courtyard", "door", "from-entry"));
        var travel = new RoomTravel(rooms, ENTRY);
        travel.enter("door").orElseThrow();
        assertTrue(travel.locked("gate"));
        var shrine = new Shrine(COURTYARD, new ContentId("rogueknight:shrine/test-shrine"));
        assertEquals(new RoomTravel.Arrival(COURTYARD, new RoomMap.Spawn(28, 36)), travel.resolveShrine(shrine));
        assertTrue(travel.locked("gate"), "previewing the resume point cannot unlock a doorway");
        assertEquals(new RoomTravel.Arrival(COURTYARD, new RoomMap.Spawn(28, 36)), travel.respawn(shrine));
        assertFalse(travel.locked("gate"));
        var obsolete = new Shrine(COURTYARD, new ContentId("rogueknight:shrine/removed"));
        assertEquals(new RoomTravel.Arrival(ENTRY, rooms.get(ENTRY).player()), travel.respawn(obsolete));
    }

    @Test
    void mutuallyExclusiveBrazierOutcomesControlDoorAfterReload() {
        var choice = new ContentId("rogueknight:choice/ashwick-brazier");
        var tend = new ContentId(choice + "/tend");
        var bank = new ContentId(choice + "/bank");
        var rooms = Map.of(ENTRY, room("door", COURTYARD, "from-entry", "gate", "from-courtyard", tend),
            COURTYARD, room("gate", ENTRY, "from-courtyard", "door", "from-entry", tend));
        RoomTravel.verifyLinks(rooms);

        for (var option : java.util.List.of(tend, bank)) {
            var base = io.github.nikeschuh.rogueknight.save.SaveSlots.newRun(93, ENTRY, 44, 52);
            var run = new io.github.nikeschuh.rogueknight.save.RunProgress(base);
            assertTrue(run.commitChoice(choice, option));
            assertFalse(run.commitChoice(choice, option.equals(tend) ? bank : tend));
            var encoded = io.github.nikeschuh.rogueknight.save.SaveCodec.encode(run.snapshot(base.player(), 10));
            var loaded = new io.github.nikeschuh.rogueknight.save.RunProgress(
                io.github.nikeschuh.rogueknight.save.SaveCodec.decode(encoded));
            var travel = new RoomTravel(rooms, ENTRY, loaded.outcomes());
            assertEquals(option, loaded.outcomes().selected(choice).orElseThrow());
            assertEquals(option.equals(tend), travel.propAvailable("door"));
            assertEquals(option.equals(tend), travel.enter("door").isPresent());
            assertEquals(option.equals(tend) ? COURTYARD : ENTRY, travel.currentRoom());
        }
        var invalid = io.github.nikeschuh.rogueknight.save.ChoiceOutcomes.from(Map.of(choice, true, tend, true, bank, true));
        assertFalse(invalid.test(tend));
        assertFalse(invalid.test(bank));
        assertFalse(io.github.nikeschuh.rogueknight.save.ChoiceOutcomes.from(Map.of(tend, true)).test(tend));
    }

    private static RoomMap room(String door, ContentId destination, String destinationSpawn, String reverse, String spawn) {
        return room(door, destination, destinationSpawn, reverse, spawn, null);
    }

    private static RoomMap room(String door, ContentId destination, String destinationSpawn, String reverse, String spawn,
                                ContentId required) {
        var map = new TiledMap();
        for (String name : new String[]{"ground", "walls", "overheads"}) {
            var layer = new TiledMapTileLayer(8, 8, 16, 16);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var collision = new MapLayer();
        collision.setName("collision");
        map.getLayers().add(collision);
        var spawns = new MapLayer();
        spawns.setName("spawns");
        for (String name : new String[]{"player", spawn}) {
            var marker = new RectangleMapObject(40, 48, 8, 8);
            marker.setName(name);
            spawns.getObjects().add(marker);
        }
        var returnPoint = new RectangleMapObject(24, 32, 8, 8);
        returnPoint.setName("shrine-return");
        spawns.getObjects().add(returnPoint);
        map.getLayers().add(spawns);
        var targets = new MapLayer();
        targets.setName("interactables");
        var marker = new RectangleMapObject(40, 64, 16, 16);
        marker.setName(door);
        marker.getProperties().put("prompt", "Enter");
        marker.getProperties().put("destinationRoom", destination.toString());
        marker.getProperties().put("destinationSpawn", destinationSpawn);
        marker.getProperties().put("arrivalDoor", reverse);
        if (required != null) marker.getProperties().put("requiresOutcome", required.value());
        targets.getObjects().add(marker);
        var shrine = new RectangleMapObject(20, 32, 16, 16);
        shrine.setName("test-shrine");
        shrine.getProperties().put("prompt", "Rest and save");
        shrine.getProperties().put("shrine", true);
        shrine.getProperties().put("respawnSpawn", "shrine-return");
        targets.getObjects().add(shrine);
        map.getLayers().add(targets);
        return new RoomMap("room.tmx", map);
    }
}

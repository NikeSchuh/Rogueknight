package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.world.RoomTravel.COURTYARD;
import static io.github.nikeschuh.rogueknight.world.RoomTravel.ENTRY;
import static org.junit.jupiter.api.Assertions.*;

final class MinimapModelTest {
    @Test
    void terrainShowsVisitedFloorsAndNeighborWallsButNoDistantGeometry() {
        var run = new RunProgress(SaveSlots.newRun(149, ENTRY, 12, 12));
        var mini = new MinimapModel(ENTRY, room(), run);
        assertEquals(80, mini.width());
        assertEquals(120, mini.height(), "minimap uses the room's non-square ground tiles");
        assertTrue(mini.terrain(0, 0, 80, 120).floor().isEmpty());
        run.visit(ENTRY, 1, 0);
        var terrain = mini.terrain(0, 0, 80, 120);
        assertEquals(1, terrain.floor().size());
        assertEquals(new RoomMap.Box(8, 0, 8, 24), terrain.floor().get(0));
        assertEquals(1, terrain.walls().size());
        assertEquals(new RoomMap.Box(16, 0, 4, 24), terrain.walls().get(0));
        assertTrue(mini.terrain(28, 0, 80, 120).walls().isEmpty());
        assertTrue(mini.terrain(0, 0, Float.POSITIVE_INFINITY, 120).floor().isEmpty());
    }

    @Test
    void shrineAndExitDiscoveryAreScopedToTheCurrentMapAndSurviveReload() {
        var anchor = SaveSlots.newRun(149, ENTRY, 12, 12);
        var run = new RunProgress(anchor);
        var mini = new MinimapModel(ENTRY, room(), run);
        run.visit(ENTRY, 1, 1);
        assertEquals(java.util.List.of("shrine"), mini.markers(id -> true).stream().map(MinimapModel.Marker::id).toList());
        // Knowing the exit's tile alone is not seeing an eligible door prompt.
        run.visit(ENTRY, 8, 2);
        assertTrue(mini.markers(id -> true).stream().noneMatch(m -> m.kind() == MinimapModel.Kind.EXIT));
        assertFalse(mini.observeExit("shrine"));
        assertTrue(mini.observeExit("east: gate"));
        assertTrue(run.autosave().pending());
        run.autosave().saved();
        assertFalse(mini.observeExit("east: gate"));
        assertFalse(run.autosave().pending());
        assertEquals(2, mini.markers(id -> true).size());
        assertEquals(1, mini.markers(id -> false).size(), "ineligible doors do not appear");
        var reload = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.autosaveSnapshot(anchor, 10))));
        var restored = new MinimapModel(ENTRY, room(), reload);
        assertEquals(mini.markers(id -> true), restored.markers(id -> true));
        assertEquals(mini.terrain(0, 0, 80, 120), restored.terrain(0, 0, 80, 120));
        var courtyard = new MinimapModel(COURTYARD, room(), reload);
        assertTrue(courtyard.markers(id -> true).isEmpty(), "same local exit ID belongs to another room");
    }

    private static RoomMap room() {
        var map = new TiledMap();
        for (String name : new String[] { "ground", "walls", "overheads" }) {
            var layer = new TiledMapTileLayer(10, 5, 8, 24);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var solids = layer(map, "collision");
        solids.getObjects().add(new RectangleMapObject(16, 0, 4, 24));
        solids.getObjects().add(new RectangleMapObject(48, 96, 8, 24));
        var spawns = layer(map, "spawns");
        spawns.getObjects().add(rectangle("player", 27, 24));
        var interactables = layer(map, "interactables");
        var shrine = rectangle("shrine", 10, 48);
        shrine.getProperties().put("prompt", "Rest at shrine");
        shrine.getProperties().put("shrine", true);
        interactables.getObjects().add(shrine);
        var exit = rectangle("east: gate", 67, 55);
        exit.getProperties().put("prompt", "Enter gate");
        exit.getProperties().put("destinationRoom", COURTYARD.value());
        exit.getProperties().put("destinationSpawn", "player");
        exit.getProperties().put("arrivalDoor", "back");
        interactables.getObjects().add(exit);
        return new RoomMap("minimap-test.tmx", map);
    }

    private static MapLayer layer(TiledMap map, String name) {
        var layer = new MapLayer();
        layer.setName(name);
        map.getLayers().add(layer);
        return layer;
    }

    private static RectangleMapObject rectangle(String name, float x, float y) {
        var object = new RectangleMapObject(x, y, 4, 4);
        object.setName(name);
        return object;
    }
}

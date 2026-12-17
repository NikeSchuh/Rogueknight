package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import static io.github.nikeschuh.rogueknight.world.RoomTravel.COURTYARD;
import static io.github.nikeschuh.rogueknight.world.RoomTravel.ENTRY;
import static org.junit.jupiter.api.Assertions.*;

final class MapExplorationTest {
    @TempDir Path temp;

    @Test
    void twoRoomsKeepIndependentTilesAndSameNameLandmarksAcrossSaveAndReturn() throws Exception {
        var anchor = SaveSlots.newRun(148, ENTRY, 10, 30);
        var run = new RunProgress(anchor);
        var entry = new MapExploration(ENTRY, room(landmark("bell", 40, 24)), run);
        assertTrue(entry.discoveredLandmarks().isEmpty());
        assertTrue(entry.observe(10, 30).isEmpty());
        entry.observe(20, 30);
        entry.observe(30, 30);
        assertTrue(entry.visited(2, 1), "8-by-24 ground tiles, not a hardcoded 16px grid");
        assertFalse(entry.visited(2, 2));
        assertFalse(run.autosave().pending(), "walking must not rewrite the save at 60 Hz");

        assertEquals("Bell", entry.observe(40, 24).get(0).label());
        assertTrue(run.autosave().pending());
        run.autosave().saved();
        assertTrue(entry.observe(40, 24).isEmpty());
        assertFalse(run.autosave().pending(), "revisiting is not a new discovery");
        assertTrue(run.discoveries().isEmpty(), "landmarks do not impersonate story facts");

        var yard = new MapExploration(COURTYARD, room(landmark("bell", 40, 24)), run);
        assertFalse(yard.visited(2, 1));
        assertTrue(yard.discoveredLandmarks().isEmpty());
        yard.observe(2, 1);
        assertEquals(1, yard.observe(40, 24).size(), "same local ID in another map is independent");

        var files = new SaveStore(temp.resolve("slot.json"));
        assertTrue(run.autosave().flush(() -> run.autosaveSnapshot(anchor, 40), files::write));
        var fromDisk = files.load().orElseThrow().snapshot();
        String json = SaveCodec.encode(fromDisk);
        assertTrue(json.contains("[1,1,3]"), "three adjacent tiles use one run");
        var loaded = new RunProgress(fromDisk);
        assertTrue(loaded.flag(MapExploration.landmarkFlag(ENTRY, "bell")));
        assertTrue(loaded.flag(MapExploration.landmarkFlag(COURTYARD, "bell")));
        var returned = new MapExploration(ENTRY, room(landmark("bell", 40, 24)), loaded);
        var restoredYard = new MapExploration(COURTYARD, room(landmark("bell", 40, 24)), loaded);
        assertTrue(returned.visited(2, 1));
        assertFalse(restoredYard.visited(2, 1));
        assertTrue(restoredYard.visited(0, 0));
        assertEquals("Bell", returned.discoveredLandmarks().get(0).label());
        assertEquals("Bell", restoredYard.discoveredLandmarks().get(0).label());
        assertTrue(returned.observe(40, 24).isEmpty());
        assertTrue(restoredYard.observe(40, 24).isEmpty());
        assertFalse(loaded.autosave().pending());
    }

    @Test
    void missingLandmarkLayerIsAllowedAndOutsidePositionsDoNotVisit() {
        var run = new RunProgress(SaveSlots.newRun(1, ENTRY, 10, 30));
        var entry = new MapExploration(ENTRY, room(), run);
        assertTrue(entry.observe(-0.2, 0).isEmpty());
        assertTrue(entry.observe(Double.NaN, 0).isEmpty());
        assertTrue(entry.observe(64, 0).isEmpty());
        assertTrue(entry.observe(0, 192).isEmpty());
        assertFalse(entry.visited(0, 0));
        assertFalse(entry.visited(8, 0));
        assertFalse(entry.visited(-1, 0));
        entry.observe(63.999, 191.999);
        assertTrue(entry.visited(7, 7));
    }

    @Test
    void invalidAndDuplicateMarkersIncludeFileAndLocalId() {
        var run = new RunProgress(SaveSlots.newRun(1, ENTRY, 10, 30));
        var bad = room(landmark("bad", 63, 24));
        var err = assertThrows(IllegalArgumentException.class, () -> new MapExploration(ENTRY, bad, run));
        assertTrue(err.getMessage().contains("test.tmx: landmark 'bad'"));
        var duplicate = room(landmark("bell", 0, 0), landmark("bell", 20, 20));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> new MapExploration(ENTRY, duplicate, run))
            .getMessage().contains("duplicate ID"));
    }

    private static RoomMap room(RectangleMapObject... landmarks) {
        var map = new TiledMap();
        for (String name : new String[] {"ground", "walls", "overheads"}) {
            var layer = new TiledMapTileLayer(8, 8, 8, 24);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var collision = new MapLayer();
        collision.setName("collision");
        map.getLayers().add(collision);
        var spawns = new MapLayer();
        spawns.setName("spawns");
        var player = new RectangleMapObject(8, 24, 4, 4);
        player.setName("player");
        spawns.getObjects().add(player);
        map.getLayers().add(spawns);
        if (landmarks.length > 0) {
            var layer = new MapLayer();
            layer.setName("landmarks");
            for (var marker : landmarks) layer.getObjects().add(marker);
            map.getLayers().add(layer);
        }
        return new RoomMap("test.tmx", map);
    }

    private static RectangleMapObject landmark(String id, float x, float y) {
        var marker = new RectangleMapObject(x, y, 4, 4);
        marker.setName(id);
        marker.getProperties().put("label", "Bell");
        return marker;
    }
}

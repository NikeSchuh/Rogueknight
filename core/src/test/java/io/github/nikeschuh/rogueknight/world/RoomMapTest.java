package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class RoomMapTest {
    @Test
    void readsVisualLayersCollisionAndNamedSpawnCenters() {
        var map = fixture();
        addSpawn(map, "player");
        addSpawn(map, "bellguard");
        var room = new RoomMap("maps/test.tmx", map);
        assertArrayEquals(new int[]{0, 1}, room.underActors());
        assertArrayEquals(new int[]{2}, room.overActors());
        assertEquals(new RoomMap.Box(16, 32, 32, 16), room.collision().get(0));
        assertEquals(new RoomMap.Spawn(36, 52), room.player());
        assertTrue(room.spawns().containsKey("bellguard"));
    }

    @Test
    void missingPlayerReportsTheMapPathAndExactRequiredName() {
        var map = fixture();
        addSpawn(map, "bellguard");
        var error = assertThrows(IllegalArgumentException.class, () -> new RoomMap("maps/test.tmx", map));
        assertEquals("maps/test.tmx: missing player spawn named 'player' in layer 'spawns'", error.getMessage());
    }

    @Test
    void clearanceChecksTheWholeFootprintRatherThanOnlyEndpoints() {
        var map = fixture();
        addSpawn(map, "player");
        var room = new RoomMap("maps/test.tmx", map);
        assertTrue(room.hasClearPassage(new RoomMap.Spawn(56, 20), new RoomMap.Spawn(56, 60), RoomMap.PLAYER_SIZE));
        assertFalse(room.hasClearPassage(new RoomMap.Spawn(50, 20), new RoomMap.Spawn(50, 60), RoomMap.PLAYER_SIZE));
    }

    private static TiledMap fixture() {
        var map = new TiledMap();
        for (var name : new String[]{"ground", "walls", "overheads"}) {
            var layer = new TiledMapTileLayer(4, 4, 16, 16);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var collision = new MapLayer();
        collision.setName("collision");
        collision.getObjects().add(new RectangleMapObject(16, 32, 32, 16));
        map.getLayers().add(collision);
        var spawns = new MapLayer();
        spawns.setName("spawns");
        map.getLayers().add(spawns);
        return map;
    }

    private static void addSpawn(TiledMap map, String name) {
        var object = new RectangleMapObject(32, 48, 8, 8);
        object.setName(name);
        map.getLayers().get("spawns").getObjects().add(object);
    }
}

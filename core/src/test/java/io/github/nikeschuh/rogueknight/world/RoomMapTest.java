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

    @Test
    void lightsLoadAtMarkerCentersAndDefaultToNone() {
        var map = fixture();
        addSpawn(map, "player");
        assertTrue(new RoomMap("maps/test.tmx", map).lights().isEmpty());
        addLight(map, "spark", 64f);
        var room = new RoomMap("maps/test.tmx", map);
        assertEquals(new PointLight(24, 34, 64, 0, 0, 1, .8f), room.pointLights().get(0));
        assertEquals("spark", room.lights().get(0).id());
        assertTrue(room.hasSpellWisps());
    }

    @Test
    void malformedLightReportsFileAndMarker() {
        var map = fixture();
        addSpawn(map, "player");
        addLight(map, "broken", 0f);
        var error = assertThrows(IllegalArgumentException.class, () -> new RoomMap("maps/test.tmx", map));
        assertTrue(error.getMessage().contains("maps/test.tmx: invalid light 'broken'"));
    }

    @Test
    void fogProfileReadsBiomeTintAndRejectsBrokenMapProperties() {
        var map = fixture();
        addSpawn(map, "player");
        assertEquals(FogProfile.CLEAR, new RoomMap("maps/test.tmx", map).fog());
        map.getProperties().put("fogTint", "64765e");
        map.getProperties().put("fogDensity", .48f);
        assertEquals(new FogProfile(0x64765e, .48f), new RoomMap("maps/test.tmx", map).fog());
        map.getProperties().put("fogDensity", Float.NaN);
        var error = assertThrows(IllegalArgumentException.class, () -> new RoomMap("maps/test.tmx", map));
        assertTrue(error.getMessage().contains("maps/test.tmx: fogTint"));
    }

    private static void addLight(TiledMap map, String id, float radius) {
        var layer = new MapLayer();
        layer.setName("lights");
        var marker = new RectangleMapObject(20, 30, 8, 8);
        marker.setName(id);
        marker.getProperties().put("radius", radius);
        marker.getProperties().put("intensity", .8f);
        marker.getProperties().put("tint", "0000ff");
        marker.getProperties().put("spellWisp", true);
        layer.getObjects().add(marker);
        map.getLayers().add(layer);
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

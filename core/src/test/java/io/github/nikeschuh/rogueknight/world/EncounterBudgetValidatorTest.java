package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class EncounterBudgetValidatorTest {
    private static final ContentId ID = new ContentId("rogueknight:room/budget-fixture");
    private static final String WATCH = "rogueknight:encounter/ashwick-watch";

    @Test void rejectsAnAuthoredTiledRoomByWeightedCostAndAttackerCount() throws Exception {
        String path = "encounter-budget/over-budget-room.tmx";
        var fixture = EncounterBudgetValidatorTest.class.getResource("/" + path);
        var realPath = Path.of(java.util.Objects.requireNonNull(fixture).toURI());
        var loader = new TmxMapLoader(file -> new FileHandle(realPath.toFile()));
        var map = loader.load(path);
        try {
            var diagnostic = rejected(map, path);
            assertTrue(diagnostic.contains(path), diagnostic);
            assertTrue(diagnostic.contains(ID.value()), diagnostic);
            assertTrue(diagnostic.contains("spawn cost 440 exceeds tier 1 budget 400"), diagnostic);
            assertTrue(diagnostic.contains("simultaneous attackers 2 exceeds limit 1"), diagnostic);
            map.getProperties().put("maxSimultaneousAttackers", 2);
            assertDoesNotThrow(() -> validateAt(map, 4));
        } finally {
            map.dispose();
        }
    }

    @Test void onlyChargesTheMostExpensiveEligibleMarkersUpToRosterSize() {
        var map = map();
        var layer = map.getLayers().get("spawns");
        encounter(layer, "a", 220);
        encounter(layer, "b", 180);
        encounter(layer, "c", 160);
        assertDoesNotThrow(() -> validateAt(map, 1));
        layer.getObjects().get("b").getProperties().put("spawnCost", 181);
        assertTrue(rejected(map, "roster.tmx").contains("spawn cost 401"));
    }

    @Test void alternativeOutcomesAreNotCountedTogetherButSeparateChoicesAre() {
        var map = map();
        var layer = map.getLayers().get("spawns");
        var a = encounter(layer, "a", 260);
        var b = encounter(layer, "b", 240);
        a.getProperties().put("requiresOutcome", "rogueknight:choice/ashwick-brazier/tend");
        b.getProperties().put("requiresOutcome", "rogueknight:choice/ashwick-brazier/bank");
        assertDoesNotThrow(() -> validateAt(map, 1));
        b.getProperties().put("requiresOutcome", "rogueknight:choice/alternate/bank");
        assertTrue(rejected(map, "choices.tmx").contains("spawn cost 500"));
    }

    @Test void samePhaseBlockersAreCheckedTogetherAgainstThePlayersFootprint() {
        var map = map();
        var spawns = map.getLayers().get("spawns");
        object(spawns, "hazard-refuge", 108, 48, 4, 4);
        var hazards = layer(map, "blocking-hazards");
        object(hazards, "north-shutter", 58, 0, 10, 44);
        assertDoesNotThrow(() -> validateAt(map, 1));
        var south = object(hazards, "south-shutter", 58, 52, 10, 44);
        // The 8 px gap is visible but smaller than Rowan's 10 px foot box.
        var text = rejected(map, "shutters.tmx");
        assertTrue(text.contains("[north-shutter, south-shutter]"), text);
        assertTrue(text.contains("no player-footprint route"), text);
        south.getRectangle().set(58, 54, 10, 42);
        assertDoesNotThrow(() -> validateAt(map, 1), "an exactly fitting gap remains traversable");
        south.getRectangle().set(58, 52, 10, 44);
        hazards.getObjects().get("north-shutter").getProperties().put("phase", "first");
        south.getProperties().put("phase", "second");
        assertDoesNotThrow(() -> validateAt(map, 1), "mutually exclusive phases cannot trap Rowan");
        hazards.getObjects().get("north-shutter").getProperties().remove("phase");
        assertTrue(rejected(map, "shutters.tmx").contains("phase 'second'"));
    }

    @Test void authoredPropertiesMustBeProperlyTypedAndPlaced() {
        var map = map();
        var object = encounter(map.getLayers().get("spawns"), "watch", "100");
        assertTrue(rejected(map, "typing.tmx").contains("spawn 'watch': spawnCost must be a Tiled integer"));
        object.getProperties().put("spawnCost", -1);
        assertTrue(rejected(map, "typing.tmx").contains("spawnCost must be a Tiled integer"));
        object.getProperties().put("spawnCost", 100);
        map.getLayers().get("spawns").getObjects().get("player").getProperties().put("spawnCost", 100);
        assertTrue(rejected(map, "typing.tmx").contains("spawnCost requires an encounter"));
        map.getLayers().get("spawns").getObjects().get("player").getProperties().remove("spawnCost");
        map.getProperties().put("maxSimultaneousAttackers", 6);
        assertTrue(rejected(map, "typing.tmx").contains("maxSimultaneousAttackers must be a Tiled integer from 0 to 4"));
        map.getProperties().remove("maxSimultaneousAttackers");
        object(layer(map, "blocking-hazards"), "only-shutter", 50, 0, 10, 44);
        assertTrue(rejected(map, "typing.tmx").contains("require a separate spawn named 'hazard-refuge'"));
    }

    private static String rejected(TiledMap map, String source) {
        return assertThrows(IllegalArgumentException.class, () -> EncounterBudgetValidator.validate(ID,
            new RoomMap(source, map), ContentLoader.loadBundled(), ThreatTiers.authored().require(1))).getMessage();
    }

    private static void validateAt(TiledMap map, int tier) {
        EncounterBudgetValidator.validate(ID, new RoomMap("fixture.tmx", map), ContentLoader.loadBundled(),
            ThreatTiers.authored().require(tier));
    }

    private static TiledMap map() {
        var map = new TiledMap();
        for (String name : List.of("ground", "walls", "overheads")) {
            var layer = new TiledMapTileLayer(8, 6, 16, 16);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        layer(map, "collision");
        object(layer(map, "spawns"), "player", 14, 46, 4, 4);
        return map;
    }

    private static MapLayer layer(TiledMap map, String name) {
        var layer = new MapLayer();
        layer.setName(name);
        map.getLayers().add(layer);
        return layer;
    }

    private static RectangleMapObject encounter(MapLayer layer, String name, Object cost) {
        var object = object(layer, name, 80 + layer.getObjects().getCount() * 5, 65, 4, 4);
        object.getProperties().put("encounter", WATCH);
        object.getProperties().put("spawnCost", cost);
        return object;
    }

    private static RectangleMapObject object(MapLayer layer, String name, float x, float y, float w, float h) {
        var object = new RectangleMapObject(x, y, w, h);
        object.setName(name);
        layer.getObjects().add(object);
        return object;
    }
}

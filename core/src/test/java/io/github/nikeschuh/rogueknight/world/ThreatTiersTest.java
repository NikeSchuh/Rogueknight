package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.content.CampaignRoute;
import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ThreatTiersTest {
    private static final CampaignRoute ROUTE = CampaignRoute.loadDefault();
    private static final ThreatTiers THREATS = ThreatTiers.authored();

    @Test void tenModestStepsFollowTheCanonicalNamesAndKeepAshwickNeutral() {
        assertEquals(10, THREATS.tiers().size());
        for (int i = 0; i < ROUTE.regions().size(); i++) {
            var region = ROUTE.regions().get(i);
            var tier = THREATS.require(i + 1);
            assertEquals(region.id(), tier.region());
            assertEquals(tier, THREATS.forRegion(region.id()));
            assertEquals(100 + i * 8, tier.healthPercent());
            assertEquals(100 + i * 6, tier.damagePercent());
            assertEquals(400 + i * 20, tier.encounterBudget());
        }
        var introduction = THREATS.forRegion(ROUTE.startsAfter());
        var ashwick = RegionCatalog.loadBundled(ContentLoader.loadBundled()).require(ROUTE.startsAfter());
        assertEquals(ashwick.difficultyTier(), introduction.level());
        assertEquals(8, introduction.scaleHealth(8));
        assertEquals(5.0, introduction.scaleDamage(5), 1e-10);
        assertEquals(2, introduction.encounterLimit(2));
        assertEquals(0, introduction.encounterLimit(0));
        assertEquals(List.of("Briarwatch", "Drowned Fen", "Emberworks", "Hollowwood", "Rimecauseway",
            "Sunken Choir", "Brass Meridian", "Carrion Heights", "Glassmere", "Black Reliquary"),
            ROUTE.regions().stream().map(CampaignRoute.Region::name).toList());
    }

    @Test void budgetLimitsOrdinarySpawnsWithoutCreatingExtraMarkersOrOverridingAuthoredCaps() {
        var low = THREATS.require(1);
        var high = THREATS.require(10);
        var encounterId = new ContentId("rogueknight:encounter/threat-test");
        var enemy = new ContentId("rogueknight:enemy/threat-test");
        var roster = new ArrayList<ContentCatalog.Enemy>();
        for (int i = 0; i < 7; i++) {
            var id = new ContentId(enemy.value() + "-" + i);
            roster.add(new ContentCatalog.Enemy(id, "Test enemy " + i, 20));
        }
        var groups = java.util.Map.of(encounterId, new ContentCatalog.Encounter(encounterId, "Threat test",
            roster.stream().map(ContentCatalog.Enemy::id).toList()));
        var enemies = roster.stream().collect(java.util.stream.Collectors.toMap(ContentCatalog.Enemy::id, e -> e));
        var catalog = new ContentCatalog(enemies, groups, java.util.Map.of(), java.util.Map.of(),
            java.util.Map.of(), java.util.Map.of());
        var roomId = new ContentId("rogueknight:room/threat-test");
        var roomy = room(8, encounterId);
        assertEquals(4, EncounterSpawns.plan(roomy, roomId, roomy.player(), 2L, catalog, ignored -> false, low).size());
        assertEquals(5, EncounterSpawns.plan(roomy, roomId, roomy.player(), 2L, catalog, ignored -> false, high).size());
        var tight = room(2, encounterId);
        var original = EncounterSpawns.plan(tight, roomId, tight.player(), 2L, catalog);
        assertEquals(original, EncounterSpawns.plan(tight, roomId, tight.player(), 2L, catalog, ignored -> false, high));
        assertEquals(2, original.size());
        assertEquals(34, high.scaleHealth(20));
        assertEquals(7.7, high.scaleDamage(5), 1e-10);
        assertEquals(Integer.MAX_VALUE, high.scaleHealth(Integer.MAX_VALUE));
    }

    @Test void rejectsGapsNonmonotonicValuesAndUnlinkedRegionsByRecord() throws IOException {
        var json = readData();
        rejected(json.replace("\"level\": 2", "\"level\": 1"), "tier 2", ".level");
        rejected(json.replace("\"healthPercent\": 108", "\"healthPercent\": 100"), "tier 2", ".healthPercent");
        rejected(json.replace("\"damagePercent\": 106", "\"damagePercent\": 100"), "tier 2", ".damagePercent");
        rejected(json.replace("\"encounterBudget\": 420", "\"encounterBudget\": 400"), "tier 2", ".encounterBudget");
        rejected(json.replace("rogueknight:region/drowned-fen", "rogueknight:region/not-real"), "tier 2", ".region");
        rejected(json.replace("\"healthPercent\": 108", "\"healthPercent\": 108.5"), "tier 2", ".healthPercent");
        rejected(json.replace("\"healthPercent\": 108", "\"healthPercent\": 108, \"healthPercent\": 109"), "tier 2", "duplicate field");
        assertThrows(IllegalArgumentException.class, () -> THREATS.require(0));
        assertThrows(IllegalArgumentException.class, () -> THREATS.require(11));
    }

    private static void rejected(String json, String record, String field) {
        var failure = assertThrows(IllegalArgumentException.class, () -> ThreatTiers.read("fixture", json, ROUTE));
        assertTrue(failure.getMessage().contains(record), failure::getMessage);
        assertTrue(failure.getMessage().contains(field), failure::getMessage);
    }

    private static String readData() throws IOException {
        try (var input = ThreatTiersTest.class.getResourceAsStream("/" + ThreatTiers.RESOURCE)) {
            return new String(java.util.Objects.requireNonNull(input).readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static RoomMap room(int cap, ContentId encounter) {
        var map = new TiledMap();
        map.getProperties().put("enemyCap", cap);
        for (var name : List.of("ground", "walls", "overheads")) {
            var layer = new TiledMapTileLayer(32, 16, 16, 16);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var collision = new MapLayer();
        collision.setName("collision");
        map.getLayers().add(collision);
        var spawns = new MapLayer();
        spawns.setName("spawns");
        var player = new RectangleMapObject(28, 28, 4, 4);
        player.setName("player");
        spawns.getObjects().add(player);
        for (int i = 0; i < 7; i++) {
            var mark = new RectangleMapObject(100 + 48 * i, 140, 4, 4);
            mark.setName("enemy-" + i);
            mark.getProperties().put("encounter", encounter.value());
            spawns.getObjects().add(mark);
        }
        map.getLayers().add(spawns);
        return new RoomMap("threat-fixture.tmx", map);
    }
}

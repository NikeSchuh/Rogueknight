package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.content.CampaignRoute;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class RegionLoaderTest {
    private static final ContentId ASHWICK = new ContentId("rogueknight:region/ashwick");
    private static final ContentId BRIARWATCH = new ContentId("rogueknight:region/briarwatch");
    private static final ContentId DROWNED_FEN = new ContentId("rogueknight:region/drowned-fen");
    private static final String MANIFEST = """
        {"regions":[
          {"id":"rogueknight:region/ashwick","rooms":["rogueknight:room/first"]},
          {"id":"rogueknight:region/briarwatch","rooms":["rogueknight:room/second"]}
        ],"rooms":[
          {"id":"rogueknight:room/first","region":"rogueknight:region/ashwick","actors":[]},
          {"id":"rogueknight:room/second","region":"rogueknight:region/briarwatch","actors":[]}
        ],"actors":[]}
        """;
    private static final String DATA = """
        {"version":1,"regions":[
          {"id":"rogueknight:region/ashwick","maps":[
            {"id":"rogueknight:room/first","asset":"maps/first.tmx","spawns":["rogueknight:encounter/guard"]}
          ],"palette":"rogueknight:lighting/indoor-amber","ambience":"audio/scene/wind.ogg","difficultyTier":1},
          {"id":"rogueknight:region/briarwatch","maps":[
            {"id":"rogueknight:room/second","asset":"maps/second.tmx","spawns":[]}
          ],"palette":"rogueknight:lighting/cool-moonlight","ambience":"audio/scene/wind.ogg","difficultyTier":3}
        ]}
        """;

    @Test void bundledProfileOwnsBothConcreteRoomsAndNotRouteReservations() {
        var areas = RegionCatalog.loadBundled(ContentLoader.loadBundled());
        var ashwick = areas.require(ASHWICK);
        assertEquals(1, ashwick.difficultyTier());
        assertEquals("rogueknight:lighting/indoor-amber", ashwick.palette().value());
        assertTrue(ashwick.ambience().isEmpty());
        assertEquals(ashwick, areas.forMap(RoomTravel.ENTRY).orElseThrow());
        assertEquals(ashwick, areas.forMap(RoomTravel.COURTYARD).orElseThrow());
        assertEquals(List.of(new ContentId("rogueknight:encounter/ashwick-watch")), ashwick.maps().get(1).spawns());
        assertTrue(areas.find(BRIARWATCH).isEmpty());
    }

    @Test void diagnosesInvalidMapPaletteAmbienceDifficultyAndSpawnContracts() {
        for (var entry : java.util.Map.of(
            ".maps[0]", DATA.replace("rogueknight:room/first", "rogueknight:room/second"),
            ".palette", DATA.replace("lighting/cool-moonlight", "lighting/missing"),
            ".ambience", DATA.replace("audio/scene/wind.ogg", "audio/../wind.ogg"),
            ".difficultyTier", DATA.replace("difficultyTier\":3", "difficultyTier\":0"),
            ".spawns", DATA.replace("encounter/guard", "encounter/gone")
        ).entrySet()) {
            var failure = assertThrows(IllegalArgumentException.class, () -> catalog(entry.getValue()));
            assertTrue(failure.getMessage().contains(entry.getKey()), failure.getMessage());
        }
        var reserved = DATA.replace("region/briarwatch", "region/drowned-fen");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> catalog(reserved))
            .getMessage().contains("reservation does not declare any playable maps"));
    }

    @Test void loadsNewBeforeReleasingOldAndKeepsSharedAssetsAndSameRegion() {
        var events = new ArrayList<String>();
        var refs = new HashMap<String, Integer>();
        var loader = new RegionLoader<String>(catalog(DATA), region -> {
            String map = region.maps().get(0).asset();
            String music = region.ambience().orElseThrow();
            for (var asset : List.of(map, music)) {
                events.add("+" + asset); refs.merge(asset, 1, Integer::sum);
            }
            return new RegionLoader.Lease<String>() {
                public String value() { return map; }
                public void close() {
                    for (var asset : List.of(map, music)) {
                        events.add("-" + asset);
                        refs.compute(asset, (id, count) -> count == 1 ? null : count - 1);
                    }
                }
            };
        });
        assertEquals("maps/first.tmx", loader.enter(ASHWICK));
        assertEquals("maps/first.tmx", loader.enter(ASHWICK));
        assertEquals("maps/second.tmx", loader.enter(BRIARWATCH));
        assertEquals(List.of("+maps/first.tmx", "+audio/scene/wind.ogg", "+maps/second.tmx",
            "+audio/scene/wind.ogg", "-maps/first.tmx", "-audio/scene/wind.ogg"), events);
        assertFalse(refs.containsKey("maps/first.tmx"));
        assertEquals(1, refs.get("audio/scene/wind.ogg"));
        loader.exit();
        assertTrue(refs.isEmpty());
        assertTrue(loader.profile().isEmpty());
        loader.close();
        assertThrows(IllegalStateException.class, () -> loader.enter(ASHWICK));
    }

    @Test void failedOrReservedTargetDoesNotUnloadCurrentRegion() {
        var disposed = new ArrayList<ContentId>();
        try (var loader = new RegionLoader<String>(catalog(DATA), region -> new RegionLoader.Lease<String>() {
            public String value() {
                if (region.id().equals(BRIARWATCH)) throw new IllegalStateException("test load failure");
                return region.id().value();
            }
            public void close() { disposed.add(region.id()); }
        })) {
            loader.enter(ASHWICK);
            assertThrows(IllegalStateException.class, () -> loader.enter(BRIARWATCH));
            assertThrows(IllegalArgumentException.class, () -> loader.enter(DROWNED_FEN));
            assertEquals(ASHWICK, loader.profile().orElseThrow().id());
            assertEquals(List.of(BRIARWATCH), disposed);
        }
        assertEquals(List.of(BRIARWATCH, ASHWICK), disposed);
    }

    private static RegionCatalog catalog(String data) {
        return RegionCatalog.read("profiles", data, "fixture manifest", MANIFEST, CampaignRoute.loadDefault(),
            key -> !key.value().endsWith("/missing"), key -> key.value().endsWith("/guard"),
            path -> List.of("maps/first.tmx", "maps/second.tmx", "audio/scene/wind.ogg").contains(path));
    }
}

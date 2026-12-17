package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import io.github.nikeschuh.rogueknight.content.CampaignRoute;
import io.github.nikeschuh.rogueknight.content.ContentId;

/** Real GL/OpenAL fixture: non-shipping profiles reuse two authored rooms and a test cue. */
public final class RegionAssetCheck extends ApplicationAdapter {
    private static final String ENTRY = "maps/ashwick-entry.tmx";
    private static final String COURTYARD = "maps/ashwick-courtyard.tmx";
    private static final String AMBIENCE = "audio/bus-check/ambience.wav";
    private static final String MANIFEST = """
        {"regions":[
          {"id":"rogueknight:region/ashwick","rooms":["rogueknight:room/first","rogueknight:room/shared"]},
          {"id":"rogueknight:region/briarwatch","rooms":["rogueknight:room/second"]},
          {"id":"rogueknight:region/drowned-fen","rooms":["rogueknight:room/broken"]}
        ],"rooms":[
          {"id":"rogueknight:room/first","region":"rogueknight:region/ashwick","actors":[]},
          {"id":"rogueknight:room/shared","region":"rogueknight:region/ashwick","actors":[]},
          {"id":"rogueknight:room/second","region":"rogueknight:region/briarwatch","actors":[]},
          {"id":"rogueknight:room/broken","region":"rogueknight:region/drowned-fen","actors":[]}
        ],"actors":[]}
        """;
    private static final String REGIONS = """
        {"version":1,"regions":[
          {"id":"rogueknight:region/ashwick","maps":[
            {"id":"rogueknight:room/first","asset":"maps/ashwick-entry.tmx","spawns":[]},
            {"id":"rogueknight:room/shared","asset":"maps/ashwick-courtyard.tmx","spawns":["rogueknight:encounter/ashwick-watch"]}
          ],"palette":"rogueknight:lighting/indoor-amber","ambience":"audio/bus-check/ambience.wav","difficultyTier":1},
          {"id":"rogueknight:region/briarwatch","maps":[
            {"id":"rogueknight:room/second","asset":"maps/ashwick-courtyard.tmx","spawns":["rogueknight:encounter/ashwick-watch"]}
          ],"palette":"rogueknight:lighting/green-woodland-shade","ambience":"audio/bus-check/ambience.wav","difficultyTier":2},
          {"id":"rogueknight:region/drowned-fen","maps":[
            {"id":"rogueknight:room/broken","asset":"maps/ashwick-entry.tmx","spawns":["rogueknight:encounter/ashwick-watch"]}
          ],"palette":"rogueknight:lighting/cool-moonlight","ambience":null,"difficultyTier":3}
        ]}
        """;

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight: Region Asset Check");
        config.setWindowedMode(640, 360);
        config.setInitialVisible(false);
        new Lwjgl3Application(new RegionAssetCheck(), config);
    }

    @Override public void create() {
        var catalog = RegionCatalog.read("GL fixture profiles", REGIONS, "GL fixture manifest",
            MANIFEST, CampaignRoute.loadDefault(), id -> LightingPresets.authored().require(id) != null,
            ignored -> true, path -> Gdx.files.classpath(path).exists());
        var manager = new AssetManager(Gdx.files::classpath);
        manager.setLoader(TiledMap.class, new TmxMapLoader(Gdx.files::classpath));
        try (var loader = new RegionLoader<>(catalog, new RegionAssetGroup(manager, rooms -> {}))) {
            var start = loader.enter(region("ashwick"));
            require(start == loader.enter(region("ashwick")), "same region reloaded");
            require(manager.isLoaded(ENTRY) && manager.isLoaded(COURTYARD), "two Ashwick maps not loaded");
            var sharedMusic = start.ambience().orElseThrow();
            var next = loader.enter(region("briarwatch"));
            require(!manager.isLoaded(ENTRY), "old unshared map retained");
            require(manager.isLoaded(COURTYARD) && manager.getReferenceCount(COURTYARD) == 1, "shared map did not survive at one reference");
            require(next.ambience().orElseThrow() == sharedMusic && manager.getReferenceCount(AMBIENCE) == 1,
                "shared streaming ambience was duplicated or released");
            try {
                loader.enter(region("drowned-fen"));
                throw new AssertionError("invalid spawn list should fail");
            } catch (IllegalArgumentException expected) {
                require(expected.getMessage().contains("spawn list"), "unexpected failure: " + expected);
            }
            require(!manager.isLoaded(ENTRY), "partial region leaked a map after rollback");
            require(loader.profile().orElseThrow().id().equals(region("briarwatch")), "failed region replaced the active region");
            loader.exit();
            require(!manager.isLoaded(COURTYARD) && !manager.isLoaded(AMBIENCE), "region exit did not unload assets");
            require(manager.getLoadedAssets() == 0, "region left texture dependencies behind");
            System.out.println("Verified real region assets: atomic switch, shared references, failed-load rollback and complete unload.");
        } finally {
            manager.dispose();
        }
        Gdx.app.exit();
    }

    private static ContentId region(String name) { return new ContentId("rogueknight:region/" + name); }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}

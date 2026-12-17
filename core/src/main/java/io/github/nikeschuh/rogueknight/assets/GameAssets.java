package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Map;

/** Game-lifetime assets shared by screens. Access and dispose on the render thread. */
public final class GameAssets implements Disposable {
    private static final String STONE = "textures/dev/mossy-stone.png";
    private static final String MISSING_STONE = "textures/dev/missing-stone.png";

    private static final String ROWAN_IDLE = "sprites/actors/rowan-idle";
    private static final String ROWAN_TRAVEL = "sprites/actors/rowan-travel";
    private static final String ROWAN_SLASH = "sprites/actors/rowan-attack-slash";

    private static final String ROOM = "maps/ashwick-entry.tmx";
    private static final String COURTYARD = "maps/ashwick-courtyard.tmx";
    private final AssetManager manager;
    private final String previewPath;
    private String failureReport;
    private Texture placeholder;
    private boolean ready;
    private ActorSpriteSet rowan;
    private RoomMap room;
    private Map<ContentId, RoomMap> rooms = Map.of();
    private String roomReport;

    public GameAssets(boolean simulateMissing) {
        previewPath = simulateMissing ? MISSING_STONE : STONE;
        manager = new AssetManager(Gdx.files::classpath);
        manager.setErrorListener((asset, error) -> {
            if (!previewPath.equals(asset.fileName)) {
                throw new IllegalStateException("Required asset failed: " + asset.fileName, error);
            }
            failureReport = "Missing asset: " + asset.fileName;
            Gdx.app.error("Assets", failureReport + " (using development placeholder)", error);
        });

        manager.setLoader(TiledMap.class, new TmxMapLoader(Gdx.files::classpath));
        var roomOptions = new TmxMapLoader.Parameters();
        roomOptions.textureMinFilter = Texture.TextureFilter.Nearest;
        roomOptions.textureMagFilter = Texture.TextureFilter.Nearest;
        manager.load(ROOM, TiledMap.class, roomOptions);
        manager.load(COURTYARD, TiledMap.class, roomOptions);

        var options = new TextureLoader.TextureParameter();
        options.minFilter = Texture.TextureFilter.Nearest;
        options.magFilter = Texture.TextureFilter.Nearest;
        manager.load(previewPath, Texture.class, options);
        manager.load(ROWAN_IDLE + ".png", Texture.class, options);
        manager.load(ROWAN_TRAVEL + ".png", Texture.class, options);
        manager.load(ROWAN_SLASH + ".png", Texture.class, options);
    }

    /** Pumps asynchronous loading and creates the fallback only once, on the render thread. */
    public boolean update() {
        if (ready) return true;
        if (!manager.update()) return false;
        if (failureReport != null) placeholder = createPlaceholder();
        var idle = manager.get(ROWAN_IDLE + ".png", Texture.class);
        var travel = manager.get(ROWAN_TRAVEL + ".png", Texture.class);
        var slash = manager.get(ROWAN_SLASH + ".png", Texture.class);
        String slashMeta = ROWAN_SLASH + ".json";
        var slashData = ActorClipData.parseSlash(slashMeta, Gdx.files.classpath(slashMeta).readString("UTF-8"),
            slash.getWidth(), slash.getHeight());
        rowan = new ActorSpriteSet(clip(ROWAN_IDLE, idle, 2), idle, clip(ROWAN_TRAVEL, travel, 4), travel, slashData, slash);
        try {
            var entry = new RoomMap(ROOM, manager.get(ROOM, TiledMap.class));
            var courtyard = new RoomMap(COURTYARD, manager.get(COURTYARD, TiledMap.class));
            var loaded = Map.of(RoomTravel.ENTRY, entry, RoomTravel.COURTYARD, courtyard);
            RoomTravel.verifyLinks(loaded);
            rooms = loaded;
            room = entry;
            Gdx.app.log("Room", "Loaded " + ROOM + ": " + room.collision().size() + " collision rectangles, "
                + room.spawns().size() + " named spawns; player at " + room.player().x() + ", " + room.player().y());
        } catch (IllegalArgumentException error) {
            roomReport = error.getMessage();
            Gdx.app.error("Room", roomReport);
        }
        ready = true;
        return true;
    }

    public int percentLoaded() {
        return ready ? 100 : Math.min(99, (int) (manager.getProgress() * 100f));
    }

    public Texture preview() {
        if (!ready) throw new IllegalStateException("Assets are still loading");
        return placeholder != null ? placeholder : manager.get(previewPath, Texture.class);
    }

    private static ActorClipData clip(String stem, Texture sheet, int frames) {
        String path = stem + ".json";
        return ActorClipData.parseLoop(path, Gdx.files.classpath(path).readString("UTF-8"),
            sheet.getWidth(), sheet.getHeight(), frames);
    }

    public ActorSpriteSet rowan() { return rowan; }
    public RoomMap room() { return room; }
    public Map<ContentId, RoomMap> rooms() { return rooms; }
    public String roomReport() { return roomReport; }

    public String failureReport() {
        return failureReport;
    }

    public String previewLabel() {
        return failureReport == null ? previewPath : "Placeholder: " + previewPath;
    }

    private Texture createPlaceholder() {
        var pixels = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        try {
            pixels.setColor(0xe83e9bff);
            pixels.fill();
            pixels.setColor(0x221829ff);
            pixels.fillRectangle(0, 0, 8, 8);
            pixels.fillRectangle(8, 8, 8, 8);
            var texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            return texture;
        } finally {
            pixels.dispose();
        }
    }

    @Override
    public void dispose() {
        try {
            if (placeholder != null) placeholder.dispose();
        } finally {
            manager.dispose();
        }
    }
}

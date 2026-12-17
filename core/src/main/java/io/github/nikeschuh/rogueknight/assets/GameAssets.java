package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import io.github.nikeschuh.rogueknight.ui.RogueSkin;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ReactionPlayer.Kind;
import io.github.nikeschuh.rogueknight.assets.ActorSpriteSet.ClipSheet;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RegionAssetGroup;
import io.github.nikeschuh.rogueknight.world.RegionCatalog;
import io.github.nikeschuh.rogueknight.world.RegionLoader;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import io.github.nikeschuh.rogueknight.world.ThreatTiers;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.world.EncounterBudgetValidator;

import java.util.EnumMap;
import java.util.Map;

/** Game-lifetime assets shared by screens. Access and dispose on the render thread. */
public final class GameAssets implements Disposable {
    private static final String STONE = "textures/dev/mossy-stone.png";
    private static final String MISSING_STONE = "textures/dev/missing-stone.png";

    private static final String ROWAN_IDLE = "sprites/actors/rowan-idle";
    private static final String ROWAN_TRAVEL = "sprites/actors/rowan-travel";
    private static final String ROWAN_SLASH = "sprites/actors/rowan-attack-slash";
    private static final Map<Kind, String> ROWAN_REACTIONS = Map.of(
        Kind.DODGE, "sprites/actors/rowan-dodge",
        Kind.STAGGER, "sprites/actors/rowan-stagger",
        Kind.FALL, "sprites/actors/rowan-fall");

    private static final ContentId ASHWICK = new ContentId("rogueknight:region/ashwick");
    private static final String TITLE_DIR = "title/";
    private static final String TITLE_META = TITLE_DIR + "hearth.json";
    private final TitleBackdropData titleData;
    private TitleBackdrop titleBackdrop;
    private final AssetManager manager;
    private final ContentCatalog content;
    private final RegionLoader<RegionAssetGroup.Loaded> regionLoader;
    private final String previewPath;
    private String failureReport;
    private Texture placeholder;
    private boolean ready;
    private Skin uiSkin;
    private float textScale = 1f;
    private ActorSpriteSet rowan;
    private PixelEffects pixelEffects;
    private CombatArtSprites combatArt;
    private AbilityIcons abilityIcons;
    private VillagerSprites villagers;
    private ElinSprites elin;
    private RoomMap room;
    private Map<ContentId, RoomMap> rooms = Map.of();
    private String roomReport;

    public GameAssets(boolean simulateMissing, ContentCatalog content) {
        this.content = content;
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
        var regionCatalog = RegionCatalog.loadBundled(content);
        regionLoader = new RegionLoader<>(regionCatalog,
            new RegionAssetGroup(manager, loaded -> validateRegionRooms(loaded, regionCatalog)));

        var options = new TextureLoader.TextureParameter();
        options.minFilter = Texture.TextureFilter.Nearest;
        options.magFilter = Texture.TextureFilter.Nearest;
        titleData = TitleBackdropData.parse(TITLE_META, Gdx.files.classpath(TITLE_META).readString("UTF-8"));
        manager.load(TITLE_DIR + titleData.image(), Texture.class, options);
        titleData.flame().frames().stream().map(TitleBackdropData.Frame::file).distinct()
            .forEach(file -> manager.load(TITLE_DIR + file, Texture.class, options));
        manager.load(previewPath, Texture.class, options);
        PixelEffects.queue(manager, options);
        CombatArtSprites.queue(manager, options);
        AbilityIcons.queue(manager, options);
        ArmorIcons.queue(manager, options);
        VillagerSprites.queue(manager, options);
        DialoguePortraits.queue(manager, options);
        ElinSprites.queue(manager, options);
        manager.load(ROWAN_IDLE + ".png", Texture.class, options);
        manager.load(ROWAN_TRAVEL + ".png", Texture.class, options);
        manager.load(ROWAN_SLASH + ".png", Texture.class, options);
        ROWAN_REACTIONS.values().forEach(stem -> manager.load(stem + ".png", Texture.class, options));
    }

    /** Pumps asynchronous loading and creates the fallback only once, on the render thread. */
    public boolean update() {
        if (ready) return true;
        if (!manager.update()) return false;
        if (failureReport != null) placeholder = createPlaceholder();
        titleBackdrop = new TitleBackdrop(titleData, manager.get(TITLE_DIR + titleData.image(), Texture.class),
            titleData.flame().frames().stream().map(frame -> manager.get(TITLE_DIR + frame.file(), Texture.class)).toList());
        pixelEffects = new PixelEffects(manager);
        combatArt = new CombatArtSprites(manager);
        abilityIcons = new AbilityIcons(manager);
        villagers = new VillagerSprites(manager);
        elin = new ElinSprites(manager);
        var idle = manager.get(ROWAN_IDLE + ".png", Texture.class);
        var travel = manager.get(ROWAN_TRAVEL + ".png", Texture.class);
        var slash = manager.get(ROWAN_SLASH + ".png", Texture.class);
        String slashMeta = ROWAN_SLASH + ".json";
        var slashData = ActorClipData.parseSlash(slashMeta, Gdx.files.classpath(slashMeta).readString("UTF-8"),
            slash.getWidth(), slash.getHeight());
        var reactions = new EnumMap<Kind, ClipSheet>(Kind.class);
        ROWAN_REACTIONS.forEach((kind, stem) -> {
            var texture = manager.get(stem + ".png", Texture.class);
            String path = stem + ".json";
            var data = ActorClipData.parseReaction(path, Gdx.files.classpath(path).readString("UTF-8"),
                texture.getWidth(), texture.getHeight(), kind);
            reactions.put(kind, new ClipSheet(data, texture));
        });
        rowan = new ActorSpriteSet(clip(ROWAN_IDLE, idle, 2), clip(ROWAN_TRAVEL, travel, 4),
            new ClipSheet(slashData, slash), reactions);
        try {
            loadRegion(ASHWICK);
            Gdx.app.log("Room", "Loaded " + room.source() + ": " + room.collision().size() + " collision rectangles, "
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

    private static ClipSheet clip(String stem, Texture sheet, int frames) {
        String path = stem + ".json";
        return new ClipSheet(ActorClipData.parseLoop(path, Gdx.files.classpath(path).readString("UTF-8"),
            sheet.getWidth(), sheet.getHeight(), frames), sheet);
    }

    public TitleBackdrop titleBackdrop() { return titleBackdrop; }

    public ElinSprites elin() { return elin; }

    public VillagerSprites villagers() { return villagers; }

    public AbilityIcons abilityIcons() { return abilityIcons; }

    public CombatArtSprites combatArt() { return combatArt; }

    public PixelEffects pixelEffects() { return pixelEffects; }

    public ActorSpriteSet rowan() { return rowan; }
    public Skin uiSkin() {
        if (uiSkin == null) {
            uiSkin = RogueSkin.create();
            DialoguePortraits.register(manager, uiSkin);
            ArmorIcons.register(manager, uiSkin);
        }
        return uiSkin;
    }

    public void setTextScale(float scale) {
        if (textScale == scale) return;
        textScale = scale;
        uiSkin().getFont("small").getData().setScale(scale);
        uiSkin().getFont("value").getData().setScale(scale);
    }

    /** Call on the render thread at a region screen transition, after leaving the old room renderer. */
    public RegionAssetGroup.Loaded loadRegion(ContentId id) {
        var selected = regionLoader.enter(id);
        rooms = selected.rooms();
        room = rooms.get(selected.profile().maps().get(0).id());
        return selected;
    }

    private void validateRegionRooms(Map<ContentId, RoomMap> loaded, RegionCatalog regionCatalog) {
        RoomTravel.verifyLinks(loaded);
        for (var entryMap : loaded.entrySet()) {
            var candidate = entryMap.getValue();
            candidate.witnessRecoveries().forEach((target, region) -> {
                var rule = io.github.nikeschuh.rogueknight.story.WitnessSeals.CAMPAIGN.rule(region).orElseThrow(() ->
                    new IllegalArgumentException(candidate.source() + ": unknown witness region '" + region + "'"));
                if (!rule.recoveryRoom().equals(entryMap.getKey()) || !rule.alternate().equals(candidate.propOutcome(target))) {
                    throw new IllegalArgumentException(candidate.source() + ": invalid witness recovery '" + target + "'");
                }
            });
            var profile = regionCatalog.forMap(entryMap.getKey()).orElseThrow();
            EncounterBudgetValidator.validate(entryMap.getKey(), candidate, content,
                ThreatTiers.authored().require(profile.difficultyTier()));
            candidate.dialogueNodes().forEach((target, id) -> {
                if (content.dialogueNode(id).isEmpty()) {
                    throw new IllegalArgumentException(candidate.source() + ": interactable '" + target
                        + "' references unknown dialogue node '" + id + "'");
                }
            });
            candidate.factSources().forEach((target, id) -> {
                if (content.factSource(id).isEmpty() || content.factsFrom(id).isEmpty()) {
                    throw new IllegalArgumentException(candidate.source() + ": interactable '" + target
                        + "' has an unlinked fact source '" + id + "'");
                }
            });
        }
    }

    public ThreatTiers.Tier activeThreat() {
        var region = regionLoader.profile().orElseThrow(() -> new IllegalStateException("No active region"));
        return ThreatTiers.authored().require(region.difficultyTier());
    }

    public ContentCatalog content() { return content; }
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
            if (uiSkin != null) uiSkin.dispose();
            if (placeholder != null) placeholder.dispose();
        } finally {
            try { regionLoader.close(); }
            finally { manager.dispose(); }
        }
    }
}

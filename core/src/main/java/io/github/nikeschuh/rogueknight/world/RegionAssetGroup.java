package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Render-thread AssetManager adapter. A lease holds one reference per unique regional asset. */
public final class RegionAssetGroup implements RegionLoader.Acquire<RegionAssetGroup.Loaded> {
    public record Loaded(RegionCatalog.Region profile, Map<ContentId, RoomMap> rooms, Optional<Music> ambience) {
        public Loaded { rooms = Map.copyOf(rooms); }
    }

    private final AssetManager manager;
    private final Consumer<Map<ContentId, RoomMap>> validate;

    /** Install a classpath-compatible TmxMapLoader on the supplied manager before loading. */
    public RegionAssetGroup(AssetManager manager, Consumer<Map<ContentId, RoomMap>> validate) {
        this.manager = Objects.requireNonNull(manager);
        this.validate = Objects.requireNonNull(validate);
    }

    @Override public RegionLoader.Lease<Loaded> load(RegionCatalog.Region profile) {
        var owned = new LinkedHashSet<String>();
        try {
            var params = new TmxMapLoader.Parameters();
            params.textureMinFilter = Texture.TextureFilter.Nearest;
            params.textureMagFilter = Texture.TextureFilter.Nearest;
            var rooms = new LinkedHashMap<ContentId, RoomMap>();
            for (var map : profile.maps()) {
                var layout = new RoomMap(map.asset(), grab(map.asset(), TiledMap.class, params, owned), profile.palette());
                var actual = layout.encounterMarkers().stream().map(EncounterSpawns.Marker::encounter)
                    .collect(Collectors.toSet());
                if (!actual.equals(new LinkedHashSet<>(map.spawns()))) throw new IllegalArgumentException(map.asset()
                    + ": Tiled encounter markers " + actual + " do not match region spawn list " + map.spawns());
                rooms.put(map.id(), layout);
            }
            var music = profile.ambience().map(path -> grab(path, Music.class, null, owned));
            var value = new Loaded(profile, rooms, music);
            validate.accept(value.rooms());
            return new RegionLoader.Lease<>() {
                private boolean open = true;
                @Override public Loaded value() { return value; }
                @Override public void close() {
                    if (open) {
                        open = false;
                        release(new ArrayList<>(owned));
                    }
                }
            };
        } catch (RuntimeException | Error failure) {
            try { release(new ArrayList<>(owned)); }
            catch (RuntimeException | Error cleanup) { if (cleanup != failure) failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private <T> T grab(String path, Class<T> assetClass,
                       com.badlogic.gdx.assets.AssetLoaderParameters<T> params, LinkedHashSet<String> owned) {
        if (owned.contains(path)) return manager.get(path, assetClass);
        var before = manager.isLoaded(path) ? manager.getReferenceCount(path) : 0;
        try {
            manager.load(path, assetClass, params);
            T value = manager.finishLoadingAsset(path);
            owned.add(path);
            return value;
        } catch (RuntimeException | Error failure) {
            // A successful installation followed by an error still created a reference.
            if (manager.isLoaded(path) && manager.getReferenceCount(path) > before) owned.add(path);
            throw failure;
        }
    }

    private void release(List<String> owned) {
        Throwable failure = null;
        for (int i = owned.size() - 1; i >= 0; i--) {
            try { manager.unload(owned.get(i)); }
            catch (RuntimeException | Error problem) {
                if (failure == null) failure = problem;
                else if (failure != problem) failure.addSuppressed(problem);
            }
        }
        if (failure instanceof RuntimeException runtime) throw runtime;
        if (failure instanceof Error error) throw error;
    }
}

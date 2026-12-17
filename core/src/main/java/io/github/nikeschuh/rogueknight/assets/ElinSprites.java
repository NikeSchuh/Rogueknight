package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import java.util.EnumMap;

/** Actor regions for Elin beside the cottage bed. The cinematic uses the same authored sheet. */
public final class ElinSprites {
    private static final String STEM = "sprites/actors/elin-idle";
    private final ActorClipData metadata;
    private final EnumMap<ActorFacing, ActorSpriteSet.Sprite[]> byFacing = new EnumMap<>(ActorFacing.class);

    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        manager.load(STEM + ".png", Texture.class, nearest);
    }

    ElinSprites(AssetManager manager) {
        var texture = manager.get(STEM + ".png", Texture.class);
        metadata = ActorClipData.parseLoop(STEM + ".json", Gdx.files.classpath(STEM + ".json").readString("UTF-8"),
            texture.getWidth(), texture.getHeight(), 2);
        int size = metadata.cellSize();
        for (var facing : ActorFacing.values()) {
            var pivot = metadata.pivot(facing);
            var pair = new ActorSpriteSet.Sprite[2];
            for (int i = 0; i < pair.length; i++) {
                var cell = new TextureRegion(texture, metadata.column(facing, i) * size, facing.row() * size, size, size);
                if (facing.mirrored()) cell.flip(true, false);
                pair[i] = new ActorSpriteSet.Sprite(cell, pivot.x(), pivot.y());
            }
            byFacing.put(facing, pair);
        }
    }

    public ActorSpriteSet.Sprite idle(ActorFacing facing, long ticks) {
        var frames = metadata.clip(facing).frames();
        int period = (frames.get(0).durationMs() + frames.get(1).durationMs()) * 60;
        long phase = Math.floorMod(ticks, period) * 1000 % period;
        return byFacing.get(facing)[phase < frames.get(0).durationMs() * 60L ? 0 : 1];
    }
}

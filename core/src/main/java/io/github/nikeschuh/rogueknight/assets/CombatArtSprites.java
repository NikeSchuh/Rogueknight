package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorClipData.ActionArt;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import java.util.EnumMap;

/** Cached LibGDX regions and facing-aware anchors for authored combat action sheets. */
public final class CombatArtSprites {
    private static final String DIR = "sprites/actors/";
    private record Sheet(ActorClipData data, EnumMap<ActorFacing, ActorSpriteSet.Sprite[]> sprites) {}
    private final EnumMap<ActionArt, Sheet> sheets = new EnumMap<>(ActionArt.class);

    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        for (var art : ActionArt.values()) manager.load(DIR + art.basename + ".png", Texture.class, nearest);
    }

    CombatArtSprites(AssetManager manager) {
        for (var art : ActionArt.values()) {
            String stem = DIR + art.basename;
            var texture = manager.get(stem + ".png", Texture.class);
            var data = ActorClipData.parseAction(stem + ".json", Gdx.files.classpath(stem + ".json").readString("UTF-8"),
                texture.getWidth(), texture.getHeight(), art);
            var sprites = new EnumMap<ActorFacing, ActorSpriteSet.Sprite[]>(ActorFacing.class);
            int size = data.cellSize();
            for (var facing : ActorFacing.values()) {
                var pivot = data.pivot(facing);
                var frames = new ActorSpriteSet.Sprite[data.clip(facing).frames().size()];
                for (int i = 0; i < frames.length; i++) {
                    var r = new TextureRegion(texture, data.column(facing, i) * size, facing.row() * size, size, size);
                    if (facing.mirrored()) r.flip(true, false);
                    frames[i] = new ActorSpriteSet.Sprite(r, pivot.x(), pivot.y());
                }
                sprites.put(facing, frames);
            }
            sheets.put(art, new Sheet(data, sprites));
        }
    }

    public ActorClipData data(ActionArt art) { return sheets.get(art).data(); }
    public ActorSpriteSet.Sprite sprite(ActionArt art, ActorFacing facing, int index) {
        return sheets.get(art).sprites().get(facing)[index];
    }
}

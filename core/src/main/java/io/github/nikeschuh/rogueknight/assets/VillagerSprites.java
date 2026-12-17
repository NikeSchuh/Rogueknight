package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.ClipPlayer;
import java.util.EnumMap;

/** Reusable native-pixel NPC clips. The AssetManager owns every sheet. */
public final class VillagerSprites {
    public enum Outfit {
        CLOAK("cloak"), APRON("apron"), HOOD("hood");
        private final String file;
        Outfit(String file) { this.file = file; }
    }

    private record Sheet(ActorClipData data, EnumMap<ActorFacing, ActorSpriteSet.Sprite[]> frames) {}
    private record Kit(Sheet idle, Sheet speech) {}
    private final EnumMap<Outfit, Kit> kits = new EnumMap<>(Outfit.class);

    private static String stem(Outfit outfit, boolean speaking) {
        return "sprites/villagers/villager-" + outfit.file + (speaking ? "-speech" : "-idle");
    }

    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        for (var outfit : Outfit.values()) {
            manager.load(stem(outfit, false) + ".png", Texture.class, nearest);
            manager.load(stem(outfit, true) + ".png", Texture.class, nearest);
        }
    }

    VillagerSprites(AssetManager manager) {
        for (var outfit : Outfit.values()) {
            kits.put(outfit, new Kit(load(manager, stem(outfit, false)), load(manager, stem(outfit, true))));
        }
    }

    private static Sheet load(AssetManager manager, String stem) {
        var texture = manager.get(stem + ".png", Texture.class);
        var path = stem + ".json";
        var data = ActorClipData.parseLoop(path, Gdx.files.classpath(path).readString("UTF-8"),
            texture.getWidth(), texture.getHeight(), 2);
        var frames = new EnumMap<ActorFacing, ActorSpriteSet.Sprite[]>(ActorFacing.class);
        var size = data.cellSize();
        for (var facing : ActorFacing.values()) {
            var pivot = data.pivot(facing);
            if (!pivot.equals(new ActorClipData.Point(16, 4))) {
                throw new IllegalArgumentException(path + ": expected foot pivot [16,28]");
            }
            var sprites = new ActorSpriteSet.Sprite[2];
            for (int i = 0; i < sprites.length; i++) {
                int column = data.column(facing, i);
                if (i != column) throw new IllegalArgumentException(path + ": expected sequential columns");
                data.anchor(facing, i, "speech");
                data.anchor(facing, i, "hand");
                var region = new TextureRegion(texture, column * size, facing.row() * size, size, size);
                if (facing.mirrored()) region.flip(true, false);
                sprites[i] = new ActorSpriteSet.Sprite(region, pivot.x(), pivot.y());
            }
            frames.put(facing, sprites);
        }
        return new Sheet(data, frames);
    }

    public Performer performer(Outfit outfit) {
        return new Performer(kits.get(outfit));
    }

    /** Per-NPC playback; time advances only when the owning simulation advances. */
    public static final class Performer {
        private final Kit kit;
        private Sheet active;
        private ActorFacing facing;
        private ClipPlayer playback;

        private Performer(Kit kit) {
            this.kit = kit;
            pose(ActorFacing.SOUTH, false);
        }

        public void pose(ActorFacing facing, boolean speaking) {
            var next = speaking ? kit.speech() : kit.idle();
            if (next != active || this.facing != facing) {
                this.facing = facing;
                active = next;
                playback = new ClipPlayer(active.data().clip(facing));
            }
        }

        public void tick(int ticks) { playback.advanceTicks(ticks); }

        public ActorSpriteSet.Sprite sprite() { return active.frames().get(facing)[playback.frameIndex()]; }

        public ActorClipData.Point anchor(String name) {
            return active.data().anchor(facing, playback.frameIndex(), name);
        }
    }
}

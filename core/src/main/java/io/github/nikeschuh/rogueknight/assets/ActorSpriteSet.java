package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.ActorLocomotion;
import io.github.nikeschuh.rogueknight.animation.SwordSwing;

import java.util.EnumMap;
import java.util.Map;

/** Prepares native-size regions without owning the AssetManager's sheet textures. */
public final class ActorSpriteSet {
    public record Sprite(TextureRegion region, int pivotX, int pivotY) {}

    private record Sheet(ActorClipData data, Map<ActorFacing, Sprite[]> sprites) {}

    private final Sheet idle;
    private final Sheet travel;
    private final Sheet slash;

    public ActorSpriteSet(ActorClipData idle, Texture idleTexture, ActorClipData travel, Texture travelTexture,
                          ActorClipData slash, Texture slashTexture) {
        for (var facing : ActorFacing.values()) {
            if (!idle.pivot(facing).equals(travel.pivot(facing)) || !idle.pivot(facing).equals(slash.pivot(facing))) {
                throw new IllegalArgumentException("Idle, travel and slash must use the same foot pivot");
            }
        }
        this.idle = build(idle, idleTexture);
        this.travel = build(travel, travelTexture);
        this.slash = build(slash, slashTexture);
    }

    private static Sheet build(ActorClipData data, Texture texture) {
        var byFacing = new EnumMap<ActorFacing, Sprite[]>(ActorFacing.class);
        int cell = data.cellSize();
        for (var facing : ActorFacing.values()) {
            var pivot = data.pivot(facing);
            var sprites = new Sprite[data.clip(facing).frames().size()];
            for (int i = 0; i < sprites.length; i++) {
                var region = new TextureRegion(texture, data.column(facing, i) * cell, facing.row() * cell, cell, cell);
                if (facing.mirrored()) region.flip(true, false);
                sprites[i] = new Sprite(region, pivot.x(), pivot.y());
            }
            byFacing.put(facing, sprites);
        }
        return new Sheet(data, byFacing);
    }

    public ActorLocomotion newLocomotion() { return new ActorLocomotion(idle.data(), travel.data()); }

    public SwordSwing newSwing() { return new SwordSwing(slash.data()); }

    public Sprite sprite(ActorLocomotion.Pose pose, SwordSwing swing) {
        if (swing.active()) return slash.sprites().get(swing.facing())[swing.frameIndex()];
        return sprite(pose);
    }

    public Sprite sprite(ActorLocomotion.Pose pose) {
        return (pose.moving() ? travel : idle).sprites().get(pose.facing())[pose.index()];
    }
}

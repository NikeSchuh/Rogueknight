package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.ActorLocomotion;
import io.github.nikeschuh.rogueknight.animation.SwordSwing;
import io.github.nikeschuh.rogueknight.animation.ReactionPlayer;
import io.github.nikeschuh.rogueknight.animation.ReactionPlayer.Kind;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator;
import io.github.nikeschuh.rogueknight.combat.CombatResources;

import java.util.EnumMap;
import java.util.Map;

/** Prepares native-size regions without owning the AssetManager's sheet textures. */
public final class ActorSpriteSet {
    public record Sprite(TextureRegion region, int pivotX, int pivotY) {}

    public record ClipSheet(ActorClipData data, Texture texture) {}

    private record Sheet(ActorClipData data, Map<ActorFacing, Sprite[]> sprites) {}

    private final Sheet idle;
    private final Sheet travel;
    private final Sheet slash;

    private final Map<Kind, Sheet> reactions;

    public ActorSpriteSet(ClipSheet idle, ClipSheet travel, ClipSheet slash, Map<Kind, ClipSheet> reactions) {
        verifyPivot(idle, travel);
        verifyPivot(idle, slash);
        this.idle = build(idle);
        this.travel = build(travel);
        this.slash = build(slash);
        var sheets = new EnumMap<Kind, Sheet>(Kind.class);
        for (var kind : Kind.values()) {
            var sheet = reactions.get(kind);
            verifyPivot(idle, sheet);
            sheets.put(kind, build(sheet));
        }
        this.reactions = Map.copyOf(sheets);
    }

    private static void verifyPivot(ClipSheet idle, ClipSheet other) {
        for (var facing : ActorFacing.values()) {
            if (!idle.data().pivot(facing).equals(other.data().pivot(facing))) {
                throw new IllegalArgumentException("Rowan clips must use the same foot pivot");
            }
        }
    }

    private static Sheet build(ClipSheet sheet) {
        var data = sheet.data();
        var texture = sheet.texture();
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

    public RowanAnimator newAnimator(CombatResources resources) {
        var clips = new EnumMap<Kind, ActorClipData>(Kind.class);
        reactions.forEach((kind, sheet) -> clips.put(kind, sheet.data()));
        return new RowanAnimator(new ActorLocomotion(idle.data(), travel.data()),
            new SwordSwing(slash.data()), new ReactionPlayer(clips), resources);
    }

    public Sprite sprite(RowanAnimator.Pose pose) {
        var sheet = switch (pose.clip()) {
            case IDLE -> idle;
            case TRAVEL -> travel;
            case SLASH -> slash;
            case DODGE -> reactions.get(Kind.DODGE);
            case STAGGER -> reactions.get(Kind.STAGGER);
            case FALL -> reactions.get(Kind.FALL);
        };
        return sheet.sprites().get(pose.facing())[pose.index()];
    }
}

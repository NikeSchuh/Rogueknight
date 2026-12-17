package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.animation.ActorClipData.ActionArt;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.ClipPlayer;
import io.github.nikeschuh.rogueknight.assets.ActorSpriteSet.Sprite;
import io.github.nikeschuh.rogueknight.assets.CombatArtSprites;

/** Dev-only visual audition; no arrow, spell, device, damage or resource spend. */
public final class CombatArtPreview {
    public enum Request { NONE, BOW, CAST, DEVICE }
    private ActionArt art;
    private ActorFacing facing;
    private ClipPlayer player;
    private int holdTicks;

    void start(Request request, ActorFacing direction, CombatArtSprites assets) {
        if (request == Request.NONE) return;
        facing = direction;
        set(switch (request) {
            case BOW -> ActionArt.BOW_DRAW;
            case CAST -> ActionArt.FOCUS_CAST;
            case DEVICE -> ActionArt.DEVICE_PLACE;
            default -> throw new IllegalStateException();
        }, assets);
    }
    void clear() { art = null; player = null; }
    void tick(CombatArtSprites assets) {
        if (player == null) return;
        for (var event : player.advanceTicks(1)) {
            Gdx.app.log("Combat art", art.basename + " " + facing + " event " + event.name() + " at " + event.frameIndex());
        }
        if (art == ActionArt.BOW_HOLD && --holdTicks == 0) set(ActionArt.BOW_LOOSE, assets);
        else if (player.complete()) {
            if (art == ActionArt.BOW_DRAW) {
                set(ActionArt.BOW_HOLD, assets);
                holdTicks = 30;
            } else clear();
        }
    }
    private void set(ActionArt value, CombatArtSprites assets) {
        art = value;
        player = new ClipPlayer(assets.data(art).clip(facing));
    }
    Sprite sprite(CombatArtSprites assets, Sprite normal) {
        return art == null ? normal : assets.sprite(art, facing, player.frameIndex());
    }
    void drawAnchors(SpriteBatch batch, Texture pixel, CombatArtSprites assets, double x, double y) {
        if (art == null) return;
        var data = assets.data(art);
        var pivot = data.pivot(facing);
        batch.begin();
        try {
            for (String key : art.anchors) {
                var point = data.anchor(facing, player.frameIndex(), key);
                float wx = Math.round(x) + point.x() - pivot.x();
                float wy = Math.round(y) + point.y() - pivot.y();
                if (key.equals("ground")) batch.setColor(.96f, .72f, .28f, 1);
                else batch.setColor(.34f, .93f, 1, 1);
                batch.draw(pixel, wx - 1, wy, 3, 1);
                batch.draw(pixel, wx, wy - 1, 1, 3);
            }
        } finally {
            batch.setColor(1,1,1,1);
            batch.end();
        }
    }
}

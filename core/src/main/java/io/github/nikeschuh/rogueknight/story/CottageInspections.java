package io.github.nikeschuh.rogueknight.story;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting.Target;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

/** The cottage's optional observations and its explicitly confirmed exit. */
public final class CottageInspections {
    public static final String RIBBON_MARKER = "cottage-wedding-ribbon";
    public static final ContentId DEPARTURE = new ContentId("rogueknight:choice/cottage-departure");
    public static final ContentId LEAVE = new ContentId("rogueknight:choice/cottage-departure/leave");
    public static final SaveSnapshot.Shrine ASHWICK_CHECKPOINT =
        new SaveSnapshot.Shrine(RoomTravel.ENTRY, SaveSlots.OPENING_SHRINE);

    private CottageInspections() {}

    public static boolean departureConfirmed(ContentId room, RunProgress run) {
        return RoomTravel.COTTAGE.equals(room) && run.outcomes().test(LEAVE);
    }

    /** Persist the same safe entry position even if closing while the reply is processed. */
    public static SaveSnapshot.Player entryPlayer(SaveSnapshot.Player from, RoomMap.Spawn entry) {
        return new SaveSnapshot.Player(RoomTravel.ENTRY, entry.x(), entry.y(), ActorFacing.SOUTH,
            from.baseAttributes(), from.health(), from.focus(), from.stamina(), from.flaskCharges());
    }

    /** Tiny original double-tailed ribbon, drawn just above the inspection marker. */
    public static void drawWeddingRibbon(SpriteBatch batch, Texture pixel, Target marker) {
        float x = Math.round(marker.centerX()), y = Math.round(marker.centerY()) + 2;
        batch.begin();
        try {
            batch.setColor(.30f, .09f, .12f, 1);
            batch.draw(pixel, x - 5, y - 2, 11, 6);
            batch.setColor(.69f, .17f, .24f, 1);
            batch.draw(pixel, x - 4, y, 4, 3);
            batch.draw(pixel, x + 1, y + 1, 4, 2);
            batch.draw(pixel, x - 3, y - 3, 2, 4);
            batch.draw(pixel, x + 2, y - 2, 2, 4);
            batch.setColor(.93f, .40f, .42f, 1);
            batch.draw(pixel, x, y, 2, 3);
        } finally {
            batch.setColor(1, 1, 1, 1);
            batch.end();
        }
    }
}

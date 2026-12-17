package io.github.nikeschuh.rogueknight.equipment.inventory;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemCatalog;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting.Target;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Courtyard sample loot and a small shared pixel marker for persistent ground items. */
public final class WorldLoot {
    public static final ContentId COURTYARD_STOCK = new ContentId("rogueknight:flag/courtyard-loot-stocked");
    private static final ContentId BLADE = new ContentId("rogueknight:item/ashwick-forge-blade");
    private static final String PREFIX = "loot/";

    private WorldLoot() {}

    public static Inventory.GroundItem practiceItem(long seed) {
        var template = ItemCatalog.loadBundled().require(BLADE);
        var identity = UUID.nameUUIDFromBytes((COURTYARD_STOCK.value() + ":" + seed).getBytes(StandardCharsets.UTF_8));
        return new Inventory.GroundItem(template.instantiate(identity), new Inventory.Placement(RoomTravel.COURTYARD, 216, 203));
    }

    public static Target target(Inventory.GroundItem loot) {
        var point = loot.placement();
        return new Target(PREFIX + loot.item().instanceId(), "Pick up " + loot.item().properties().name(),
            new RoomMap.Box((float) point.x() - 6, (float) point.y() - 5, 12, 10));
    }

    public static boolean isLoot(Target target) { return target.id().startsWith(PREFIX); }

    public static UUID id(Target target) { return UUID.fromString(target.id().substring(PREFIX.length())); }

    public static void draw(SpriteBatch batch, Texture pixel, List<Inventory.GroundItem> loot) {
        if (loot.isEmpty()) return;
        batch.begin();
        try {
            for (var drop : loot) {
                float x = Math.round(drop.placement().x());
                float y = Math.round(drop.placement().y());
                batch.setColor(.10f, .08f, .12f, .75f);
                batch.draw(pixel, x - 5, y - 3, 10, 4);
                batch.setColor(.40f, .33f, .23f, 1);
                batch.draw(pixel, x - 4, y - 1, 8, 4);
                batch.setColor(.84f, .73f, .44f, 1);
                batch.draw(pixel, x - 3, y + 2, 6, 2);
                batch.setColor(.82f, .90f, .91f, 1);
                batch.draw(pixel, x - 1, y + 4, 2, 2);
            }
        } finally {
            batch.setColor(1, 1, 1, 1);
            batch.end();
        }
    }
}

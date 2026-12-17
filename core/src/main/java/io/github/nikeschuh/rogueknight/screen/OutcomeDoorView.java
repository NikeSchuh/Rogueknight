package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

/** Small watch postern prop: a light through the opening, or an obvious crossbar. */
final class OutcomeDoorView {
    private OutcomeDoorView() {}

    static void draw(SpriteBatch batch, Texture pixel, RoomTravel travel) {
        var room = travel.room();
        batch.begin();
        for (var prop : room.interactables()) {
            if (room.propOutcome(prop.id()) == null || !room.doors().containsKey(prop.id())) continue;
            float x = Math.round(prop.centerX()), y = Math.round(prop.centerY());
            batch.setColor(.23f, .20f, .18f, 1);
            batch.draw(pixel, x - 11, y - 2, 22, 24);
            batch.setColor(.55f, .46f, .33f, 1);
            batch.draw(pixel, x - 9, y + 20, 18, 3);
            boolean open = travel.propAvailable(prop.id());
            if (open) {
                batch.setColor(.12f, .12f, .15f, 1);
                batch.draw(pixel, x - 7, y, 14, 19);
                batch.setColor(.83f, .57f, .24f, 1);
                batch.draw(pixel, x - 7, y, 14, 3);
            } else {
                batch.setColor(.34f, .20f, .14f, 1);
                batch.draw(pixel, x - 8, y, 16, 20);
                batch.setColor(.68f, .39f, .22f, 1);
                batch.draw(pixel, x - 9, y + 8, 18, 4);
                batch.setColor(.74f, .70f, .58f, 1);
                batch.draw(pixel, x - 6, y + 9, 2, 2);
                batch.draw(pixel, x + 5, y + 9, 2, 2);
            }
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }
}

package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting.Target;

import java.util.List;

/** Stone-and-amber placeholder shrine with a readable silhouette at native zoom. */
final class ShrineView {
    private ShrineView() {}

    static void draw(SpriteBatch batch, Texture pixel, List<Target> shrines) {
        if (shrines.isEmpty()) return;
        batch.begin();
        for (var shrine : shrines) {
            float x = Math.round(shrine.centerX()), y = Math.round(shrine.centerY());
            batch.setColor(.16f, .12f, .10f, 1f);
            batch.draw(pixel, x - 9, y - 5, 18, 8);
            batch.draw(pixel, x - 5, y + 3, 10, 16);
            batch.setColor(.44f, .38f, .34f, 1f);
            batch.draw(pixel, x - 7, y - 2, 14, 4);
            batch.draw(pixel, x - 3, y + 2, 6, 14);
            batch.setColor(.85f, .48f, .19f, 1f);
            batch.draw(pixel, x - 5, y + 13, 10, 4);
            batch.draw(pixel, x - 2, y + 17, 4, 6);
            batch.setColor(1f, .85f, .43f, 1f);
            batch.draw(pixel, x - 1, y + 17, 2, 4);
            batch.setColor(.57f, .29f, .13f, 1f);
            rune(batch, pixel, x, y + 7);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }
    static void drawEmissive(SpriteBatch batch, Texture pixel, List<Target> shrines) {
        if (shrines.isEmpty()) return;
        batch.begin();
        batch.setColor(.92f, .48f, .13f, .48f);
        for (var shrine : shrines) {
            rune(batch, pixel, Math.round(shrine.centerX()), Math.round(shrine.centerY()) + 7);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    private static void rune(SpriteBatch batch, Texture pixel, float x, float y) {
        batch.draw(pixel, x, y + 2, 1, 2);
        batch.draw(pixel, x - 2, y + 1, 1, 1);
        batch.draw(pixel, x + 2, y + 1, 1, 1);
        batch.draw(pixel, x - 1, y, 3, 1);
        batch.draw(pixel, x, y - 2, 1, 2);
    }
}

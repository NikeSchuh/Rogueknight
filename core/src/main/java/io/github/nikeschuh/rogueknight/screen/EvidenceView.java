package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting.Target;
import java.util.List;

/** Small original slate marker for an inspectable written source. */
final class EvidenceView {
    private EvidenceView() {}

    static void draw(SpriteBatch batch, Texture pixel, List<Target> markers) {
        if (markers.isEmpty()) return;
        batch.begin();
        for (var marker : markers) {
            float x = Math.round(marker.centerX()), y = Math.round(marker.centerY());
            batch.setColor(.08f,.07f,.09f,.76f);
            batch.draw(pixel, x - 8, y - 5, 16, 5);
            batch.setColor(.33f,.31f,.29f,1);
            batch.draw(pixel, x - 7, y - 2, 14, 10);
            batch.setColor(.57f,.51f,.41f,1);
            batch.draw(pixel, x - 7, y + 7, 14, 1);
            batch.draw(pixel, x - 4, y + 4, 8, 1);
            batch.draw(pixel, x - 4, y + 2, 6, 1);
            batch.draw(pixel, x - 4, y, 4, 1);
        }
        batch.setColor(1,1,1,1);
        batch.end();
    }
    static void drawThreads(SpriteBatch batch, Texture pixel, List<Target> markers) {
        if (markers.isEmpty()) return;
        batch.begin();
        for (var marker : markers) {
            float x = Math.round(marker.centerX()), y = Math.round(marker.centerY());
            batch.setColor(.16f, .11f, .12f, 1);
            batch.draw(pixel, x - 7, y - 4, 14, 8);
            batch.setColor(.69f, .22f, .19f, 1);
            batch.draw(pixel, x - 5, y - 1, 8, 2);
            batch.draw(pixel, x + 2, y - 3, 3, 2);
            batch.setColor(.95f, .52f, .36f, 1);
            batch.draw(pixel, x - 5, y + 1, 4, 1);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }
}

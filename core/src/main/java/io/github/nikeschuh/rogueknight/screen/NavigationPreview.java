package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.world.EnemyNavigation;
import io.github.nikeschuh.rogueknight.world.EnemyNavigation.Walker;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.List;

/** Short development demonstration using the actual Ashwick door collision. */
final class NavigationPreview {
    private final EnemyNavigation navigation;
    private final List<Walker> walkers;

    NavigationPreview(RoomMap room) {
        navigation = new EnemyNavigation(FootCollision.forRoom(room), 1);
        walkers = List.of(
            new Walker(70, new Point(200, 56), new Point(200, 8)),
            new Walker(71, new Point(200, 88), new Point(216, 8)));
    }

    void step() { navigation.step(walkers); }

    String status() {
        return "Doorway paths: " + walkers.stream().filter(Walker::arrived).count()
            + "/2 through | Repaths: " + navigation.repathsUsed() + "/1";
    }

    void draw(SpriteBatch batch, Texture pixel) {
        batch.begin();
        for (var walker : walkers) {
            if (walker.id() == 70) batch.setColor(.96f, .62f, .25f, 1);
            else batch.setColor(.37f, .81f, .94f, 1);
            for (var waypoint : walker.waypoints()) {
                batch.draw(pixel, (float) waypoint.x() - 1, (float) waypoint.y() - 1, 2, 2);
            }
            var p = walker.position();
            batch.draw(pixel, (float) p.x() - 6, (float) p.y() - 4, 12, 8);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }
}

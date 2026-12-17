package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Signal;

import java.util.List;

/** Draws the active sword sweep and any development target supplied by the preview hook. */
final class CombatPreview {
    private CombatPreview() {}

    static void sweep(SpriteBatch batch, TextureRegion pixel, SwordArc arc, List<Bounds> walls) {
        arcOutline(batch, pixel, arc, walls, 0.75f, 0.86f, 1f);
    }

    private static void arcOutline(SpriteBatch batch, TextureRegion pixel, SwordArc arc, List<Bounds> walls,
                                   float r, float g, float b) {
        batch.begin();
        batch.setColor(r, g, b, 0.82f);
        double px = 0;
        double py = 0;
        double previousRadius = 0;
        for (int i = 0; i <= 28; i++) {
            double offset = arc.halfAngleRadians() * (2.0 * i / 28 - 1);
            var ray = arc.direction().rotate(offset);
            double radius = Math.max(0, arc.visibleRadius(ray, walls) - 0.75);
            double x = arc.x() + ray.x() * radius;
            double y = arc.y() + ray.y() * radius;
            if (i > 0 && Math.abs(radius - previousRadius) < 6) {
                float width = (float) Math.hypot(x - px, y - py);
                float rotation = (float) Math.toDegrees(Math.atan2(y - py, x - px));
                batch.draw(pixel, (float) px, (float) py - 1, 0, 1, width, 2, 1, 1, rotation);
            }
            px = x;
            py = y;
            previousRadius = radius;
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    static void dodgeRing(SpriteBatch batch, Texture pixel, double x, double y) {
        batch.begin();
        batch.setColor(.25f, .9f, 1f, 1f);
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.PI / 16;
            batch.draw(pixel, Math.round(x + 13 * Math.cos(angle)) - 1,
                Math.round(y + 7 * Math.sin(angle)) - 1, 2, 2);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    static void stunMarks(SpriteBatch batch, Texture pixel, double x, double y) {
        batch.begin();
        batch.setColor(1f, .73f, .32f, 1f);
        float px = Math.round(x);
        float py = Math.round(y) + 32;
        batch.draw(pixel, px - 7, py - 1, 3, 3);
        batch.draw(pixel, px - 1, py + 1, 3, 4);
        batch.draw(pixel, px + 5, py - 1, 3, 3);
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    static void scout(SpriteBatch batch, Texture pixel, Point home, Signal signal) {
        batch.begin();
        switch (signal) {
            case SIGHT -> batch.setColor(.98f, .34f, .26f, 1);
            case HEARING -> batch.setColor(.98f, .73f, .35f, 1);
            default -> batch.setColor(.36f, .68f, .72f, 1);
        }
        float x = (float) home.x();
        float y = (float) home.y();
        batch.draw(pixel, x - 5, y - 2, 10, 4);
        batch.draw(pixel, x - 2, y - 5, 4, 10);
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    static void dummies(SpriteBatch batch, Texture pixel, List<Target> targets) {
        dummies(batch, pixel, targets, ignored -> false);
    }

    static void dummies(SpriteBatch batch, Texture pixel, List<Target> targets, java.util.function.LongPredicate flash) {
        if (targets.isEmpty()) return;
        batch.begin();
        for (var target : targets) {
            var b = target.hurtbox();
            float x = (float) b.left();
            float y = (float) b.bottom();
            float w = (float) b.width();
            float h = (float) b.height();
            if (target.health().current() == 0) {
                batch.setColor(.42f, .29f, .22f, 1);
                batch.draw(pixel, x - 1, y + 1, w + 2, 4);
                continue;
            }
            batch.setColor(.42f, .29f, .22f, 1);
            batch.draw(pixel, x, y, w, h);
            if (flash.test(target.id())) batch.setColor(1f, .94f, .79f, 1);
            else batch.setColor(.86f, .53f, .30f, 1);
            batch.draw(pixel, x + 2, y + 2, w - 4, h - 4);
            batch.setColor(.23f, .10f, .11f, 1);
            batch.draw(pixel, x - 1, y + h + 2, w + 2, 2);
            batch.setColor(.45f, .90f, .64f, 1);
            batch.draw(pixel, x - 1, y + h + 2, (w + 2) * target.health().current() / target.health().capacity(), 2);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }
}

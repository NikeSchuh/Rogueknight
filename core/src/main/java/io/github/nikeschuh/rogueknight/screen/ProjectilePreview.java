package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile.Step;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

import java.util.Map;

/** Development test shot. Its fading trail ends at the exact swept impact. */
final class ProjectilePreview {
    private static final int TRAIL_TICKS = 15;
    private static final Profile SHOT = new Profile(18, Map.of());
    private CombatProjectile projectile;
    private Step trace;
    private int traceTicks;

    void launch(Point from, Direction direction, Attacker shooter) {
        projectile = new CombatProjectile(from, direction, 96, 1, 2, shooter, SHOT);
        trace = null;
    }

    Step step(Iterable<Bounds> walls, Iterable<Target> targets) {
        if (traceTicks > 0) traceTicks--;
        if (projectile == null) return null;
        trace = projectile.step(walls, targets);
        traceTicks = TRAIL_TICKS;
        if (trace.status() != CombatProjectile.Status.FLYING) projectile = null;
        return trace;
    }

    void draw(SpriteBatch batch, TextureRegion pixel) {
        if (trace == null || traceTicks == 0) return;
        float x = (float) trace.from().x();
        float y = (float) trace.from().y();
        double dx = trace.to().x() - x;
        double dy = trace.to().y() - y;
        batch.begin();
        batch.setColor(.68f, .87f, 1f, traceTicks / (float) TRAIL_TICKS);
        batch.draw(pixel, x, y - 1, 0, 1, (float) Math.hypot(dx, dy), 2, 1, 1,
            (float) Math.toDegrees(Math.atan2(dy, dx)));
        if (trace.status() == CombatProjectile.Status.WALL || trace.status() == CombatProjectile.Status.TARGET) {
            batch.setColor(1f, .82f, .36f, traceTicks / (float) TRAIL_TICKS);
            batch.draw(pixel, (float) trace.to().x() - 2, (float) trace.to().y() - 2, 4, 4);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }
}

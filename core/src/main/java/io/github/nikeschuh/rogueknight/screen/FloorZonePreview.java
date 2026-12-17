package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.combat.*;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.TimedFloorZone.*;

import java.util.List;
import java.util.Map;

/** Development-only entry, pulse and expiry demonstration with Rowan as the occupant. */
final class FloorZonePreview {
    static final long SOURCE_ID = 98;
    private static final int INTERVAL = 90;
    private static final Attacker SOURCE = new Attacker(SOURCE_ID, Faction.ENEMY, CombatAttributes.ROWAN_BASE);
    private static final DamageFormula.Profile DAMAGE = new DamageFormula.Profile(6, Map.of());

    record Outcome(String message, HitDetection.Hit hit) {}

    private final TimedFloorZone zone;
    private final Point center;
    private final GroundWarningRenderer renderer;
    private int flashTicks;

    FloorZonePreview(Point center) {
        this.center = center;
        var shape = new GroundFootprint.Circle(center, 23);
        zone = new TimedFloorZone(shape, 250, INTERVAL);
        renderer = new GroundWarningRenderer(shape, center);
    }

    Point center() { return center; }

    boolean expired() { return zone.expired(); }

    Outcome step(Point feet, Target target) {
        if (flashTicks > 0) flashTicks--;
        Outcome outcome = null;
        for (var event : zone.step(List.of(new Occupant(target.id(), feet)))) {
            if (event instanceof Entry) outcome = new Outcome("Floor zone entered", null);
            else if (event instanceof Pulse pulse) {
                flashTicks = 10;
                if (pulse.actorIds().isEmpty()) return new Outcome("Floor pulse: clear", null);
                var attack = new AttackState();
                attack.start(new AttackState.Timing(1, 1, 1));
                attack.step();
                // Zone occupancy is authoritative; shared hit detection applies faction and damage rules.
                var hits = HitDetection.resolve(attack, SOURCE, DAMAGE, target.hurtbox(), List.of(target));
                return hits.isEmpty() ? new Outcome("Floor pulse: blocked", null)
                    : new Outcome("Floor pulse", hits.get(0));
            } else if (event instanceof Expiry) return new Outcome("Floor zone expired", null);
        }
        return outcome;
    }

    HitDetection.Bounds cueBounds() { return flashTicks == 0 ? renderer.cueBounds() : null; }

    void drawCue(SpriteBatch batch, Texture pixel) {
        if (flashTicks == 0) renderer.drawCue(batch, pixel, zone.ticksUntilCue(), INTERVAL);
    }

    void protectFog(SpriteBatch batch, Texture pixel) {
        renderer.protectFog(batch, pixel);
        drawCue(batch, pixel);
    }

    void protectWarning(SpriteBatch batch, Texture pixel) {
        renderer.protectOutline(batch, pixel);
        drawCue(batch, pixel);
    }

    void draw(SpriteBatch batch, Texture pixel, boolean reduced) {
        renderer.drawFill(batch, pixel, zone.ticksUntilCue(), INTERVAL, flashTicks > 0, reduced);
    }
}

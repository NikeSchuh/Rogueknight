package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.Faction.*;
import static io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel.*;
import static org.junit.jupiter.api.Assertions.*;

final class HitDetectionTest {
    private static final Bounds SLASH = new Bounds(0, 0, 16, 16);
    private static final Bounds INSIDE = new Bounds(8, 8, 6, 6);
    private static final Attacker ROWAN = new Attacker(1, PLAYER, CombatAttributes.ROWAN_BASE);
    private static final Profile DAMAGE = new Profile(PHYSICAL, 20, Map.of());
    private static final Timing TIMING = new Timing(2, 6, 2);

    private Target target(long id, Faction faction, Bounds bounds, int hp) {
        return new Target(id, faction, bounds, new ResourcePool(hp), new Defense(0, Map.of()));
    }

    @Test
    void lingeringOverlapAndDuplicateHurtboxesDamageOneTargetOncePerSwing() {
        var attack = new AttackState();
        var foe = target(2, ENEMY, INSIDE, 100);
        var duplicate = new Target(foe.id(), foe.faction(), SLASH, foe.health(), foe.defense());
        var targets = List.of(foe, duplicate);

        assertTrue(attack.start(TIMING));
        assertTrue(HitDetection.resolve(attack, ROWAN, DAMAGE, SLASH, targets).isEmpty());
        attack.step();
        assertTrue(attack.step());
        assertEquals(List.of(new Hit(2, PHYSICAL, 20)), HitDetection.resolve(attack, ROWAN, DAMAGE, SLASH, targets));
        for (int i = 0; i < 8; i++) {
            attack.step();
            assertTrue(HitDetection.resolve(attack, ROWAN, DAMAGE, SLASH, targets).isEmpty());
        }
        assertEquals(80, foe.health().current());

        assertTrue(attack.start(TIMING));
        attack.step();
        attack.step();
        assertEquals(1, HitDetection.resolve(attack, ROWAN, DAMAGE, SLASH, targets).size());
        assertEquals(60, foe.health().current());
    }

    @Test
    void damagesOnlyLivingHostileOverlapsAndAllowsMoreThanOneDistinctEnemy() {
        var attack = new AttackState();
        attack.start(new Timing(1, 2, 1));
        attack.step();
        var self = target(1, ENEMY, INSIDE, 100); // Even a stale faction cannot make the owner its own target.
        var ally = target(3, PLAYER, INSIDE, 100);
        var neutral = target(4, NEUTRAL, INSIDE, 100);
        var edge = target(5, ENEMY, new Bounds(16, 0, 6, 6), 100); // Shared edge is not an overlap.
        var defeated = target(6, ENEMY, INSIDE, 0);
        var firstEnemy = target(7, ENEMY, INSIDE, 100);
        var otherEnemy = target(8, ENEMY, INSIDE, 5);
        var hits = HitDetection.resolve(attack, ROWAN, DAMAGE, SLASH,
            List.of(self, ally, neutral, edge, defeated, firstEnemy, otherEnemy));
        assertEquals(List.of(new Hit(7, PHYSICAL, 20), new Hit(8, PHYSICAL, 5, true)), hits);
        assertEquals(80, firstEnemy.health().current());
        assertEquals(0, otherEnemy.health().current());
        assertEquals(100, self.health().current());
        assertEquals(100, ally.health().current());
        assertEquals(100, neutral.health().current());
        assertEquals(100, edge.health().current());
    }

    @Test
    void enemiesCanHitPlayerFactionAndAnAlreadyHitActorCannotBeHitOnReentry() {
        var attack = new AttackState();
        attack.start(new Timing(1, 4, 1));
        attack.step();
        var enemy = new Attacker(9, ENEMY, ROWAN.attributes());
        var ally = target(10, ENEMY, INSIDE, 100);
        var player = target(1, PLAYER, INSIDE, 100);
        assertEquals(1, HitDetection.resolve(attack, enemy, DAMAGE, SLASH, List.of(ally, player)).size());
        attack.step();
        assertTrue(HitDetection.resolve(attack, enemy, DAMAGE, SLASH, List.of(ally)).isEmpty());
        attack.step();
        assertTrue(HitDetection.resolve(attack, enemy, DAMAGE, SLASH, List.of(player)).isEmpty());
        assertEquals(80, player.health().current());
        assertEquals(100, ally.health().current());
    }
}

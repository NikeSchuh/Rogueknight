package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class LongbowAbilityTest {
    private static final Point ORIGIN = new Point(0, 0);
    private static final Direction EAST = new Direction(1, 0);

    private final LongbowAbility bow = new LongbowAbility();
    private final CombatResources resources = new CombatResources(DerivedCombatStats.from(CombatAttributes.ROWAN_BASE));

    @Test
    void chargeAndAgilityIncreaseDamageButChargeStopsAtItsCap() {
        var tap = hit(0, 10);
        var partial = hit(13, 10);
        var full = hit(25, 10);
        var longHold = hit(120, 10);
        var higherAgility = hit(0, 30);
        var fastDraw = hit(13, 30);

        assertEquals(16, tap);
        assertTrue(partial > tap);
        assertTrue(partial < full);
        assertEquals(22, full);
        assertEquals(full, longHold);
        assertEquals(36, higherAgility);
        assertTrue(fastDraw - higherAgility > partial - tap);
    }

    @Test
    void interruptedChargeDoesNotFireOrCarryOverAndReleasePaysOnce() {
        assertTrue(bow.begin(resources));
        hold(20);
        assertFalse(bow.begin(resources));
        assertEquals(20, bow.chargeTicks());
        bow.cancel();
        hold(20);
        assertEquals(0, bow.chargeTicks());
        assertFalse(bow.charging());
        assertTrue(bow.release(resources, archer(10), ORIGIN, EAST).isEmpty());
        assertEquals(100, resources.stamina().current());

        assertTrue(bow.begin(resources));
        var shot = bow.release(resources, archer(10), ORIGIN, EAST).orElseThrow();
        assertEquals(16, shot.step(List.of(), List.of(enemy(6))).hit().healthLost());
        assertTrue(bow.release(resources, archer(10), ORIGIN, EAST).isEmpty());
        assertEquals(86, resources.stamina().current());
    }

    @Test
    void affordabilityIsCheckedOnBeginAndAgainOnRelease() {
        assertTrue(bow.begin(resources));
        resources.stamina().trySpend(100);
        assertTrue(bow.release(resources, archer(10), ORIGIN, EAST).isEmpty());
        assertFalse(bow.charging());
        assertFalse(bow.begin(resources));
        assertEquals(0, resources.stamina().current());
    }

    @Test
    void thinWallBlocksArrowBeforeTargetInsideTheSameTick() {
        assertTrue(bow.begin(resources));
        hold(80);
        var target = enemy(6);
        var arrow = bow.release(resources, archer(10), ORIGIN, EAST).orElseThrow();

        var stopped = arrow.step(List.of(new Bounds(3, -3, 0.25, 6)), List.of(target));
        assertEquals(CombatProjectile.Status.WALL, stopped.status());
        assertEquals(new Point(2.5, 0), stopped.to());
        assertNull(stopped.hit());
        assertNull(arrow.step(List.of(), List.of(target)).hit());
        assertEquals(100, target.health().current());
    }

    private int hit(int ticks, int agility) {
        resources.restoreAtShrine();
        assertTrue(bow.begin(resources));
        hold(ticks);
        assertEquals(Math.min(ticks, LongbowAbility.MAX_CHARGE_TICKS), bow.chargeTicks());
        var shot = bow.release(resources, archer(agility), ORIGIN, EAST).orElseThrow();
        var result = shot.step(List.of(), List.of(enemy(6)));
        assertEquals(CombatProjectile.Status.TARGET, result.status());
        return result.hit().healthLost();
    }

    private void hold(int ticks) {
        for (int i = 0; i < ticks; i++) bow.step();
    }

    private static Attacker archer(int agility) {
        return new Attacker(1, Faction.PLAYER, new CombatAttributes.Values(10, agility, 10, 10));
    }

    private static Target enemy(double x) {
        return new Target(2, Faction.ENEMY, new Bounds(x, -2, 2, 4), new ResourcePool(100), new Defense(0, Map.of()));
    }
}

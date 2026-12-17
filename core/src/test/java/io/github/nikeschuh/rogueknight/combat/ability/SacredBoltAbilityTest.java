package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile.Status;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Payment;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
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

final class SacredBoltAbilityTest {
    private static final Point ORIGIN = new Point(0, 0);
    private static final Direction EAST = new Direction(1, 0);

    private static Attacker attacker(int faith) {
        return new Attacker(1, Faction.PLAYER, new Values(10, 10, faith, 10));
    }

    private static CombatResources resources(Attacker attacker) {
        return new CombatResources(DerivedCombatStats.from(attacker.attributes()));
    }

    private static Target target(long id, Faction faction, double x) {
        return new Target(id, faction, new Bounds(x, -2, 1, 4), new ResourcePool(100),
            new Defense(1000, Map.of(Channel.SACRED, 25)));
    }

    @Test
    void focusIsPaidBeforeReleaseAndOnePaymentCanOnlyLaunchOnce() {
        var attacker = attacker(10);
        var resources = resources(attacker);
        int cost = SacredBoltAbility.DATA.cost().focus();
        resources.focus().drain(resources.focus().current() - cost + 1);
        assertEquals(Payment.NOT_ENOUGH_FOCUS, SacredBoltAbility.begin(resources).payment());
        assertTrue(SacredBoltAbility.begin(resources).cast().isEmpty());
        assertEquals(cost - 1, resources.focus().current());
        resources.focus().recover(1);

        var start = SacredBoltAbility.begin(resources);
        assertEquals(Payment.PAID, start.payment());
        var paid = start.cast().orElseThrow();
        assertEquals(0, resources.focus().current());
        assertEquals(resources.stamina().capacity(), resources.stamina().current());
        assertTrue(paid.release(ORIGIN, EAST, attacker).isPresent());
        assertTrue(paid.release(ORIGIN, EAST, attacker).isEmpty());
    }

    @Test
    void faithIncreasesSacredDamageAndOnlyTheNearestHostileIsHit() {
        var attacker = attacker(10);
        var closest = target(2, Faction.ENEMY, 3);
        var ally = target(3, Faction.PLAYER, 2);
        var farther = target(4, Faction.ENEMY, 5);
        var targets = List.of(farther, ally, closest);
        var bolt = SacredBoltAbility.begin(resources(attacker)).cast().orElseThrow()
            .release(ORIGIN, EAST, attacker).orElseThrow();

        var impact = bolt.step(List.of(), targets);
        assertEquals(Status.TARGET, impact.status());
        assertEquals(2, impact.hit().targetId());
        assertEquals(Channel.SACRED, impact.hit().channel());
        assertEquals(17, impact.hit().healthLost(), "Sacred resistance, not physical armor, reduces the bolt");
        assertNull(bolt.step(List.of(), targets).hit());
        assertEquals(83, closest.health().current());
        assertEquals(100, ally.health().current());
        assertEquals(100, farther.health().current());

        var higherFaith = attacker(20);
        var stronger = SacredBoltAbility.begin(resources(higherFaith)).cast().orElseThrow()
            .release(ORIGIN, EAST, higherFaith).orElseThrow();
        assertEquals(28, stronger.step(List.of(), targets).hit().healthLost());
    }

    @Test
    void aThinWallStopsTheBoltWithoutDamagingTheTargetOrProducingALaterHit() {
        var attacker = attacker(10);
        var target = target(2, Faction.ENEMY, 5);
        var wall = new Bounds(4, -2, 0.125, 4);
        var bolt = SacredBoltAbility.begin(resources(attacker)).cast().orElseThrow()
            .release(ORIGIN, EAST, attacker).orElseThrow();

        var impact = bolt.step(List.of(wall), List.of(target));
        assertEquals(Status.WALL, impact.status());
        assertEquals(new Point(3, 0), impact.to());
        assertNull(impact.hit());
        assertNull(bolt.step(List.of(), List.of(target)).hit());
        assertEquals(100, target.health().current());
    }
}

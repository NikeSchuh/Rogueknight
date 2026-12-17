package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatProjectile.Status;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class CombatProjectileTest {
    private CombatProjectile fastShot() {
        return new CombatProjectile(new Point(0, 0), new Direction(1, 0), 128, 1, 3,
            new Attacker(1, Faction.PLAYER, CombatAttributes.ROWAN_BASE), new Profile(18, Map.of()));
    }

    private Target target(long id, Faction faction, double x) {
        return new Target(id, faction, new Bounds(x, -3, 5, 6), new ResourcePool(40), new Defense(0, Map.of()));
    }

    @Test
    void onePixelWallStopsAOneHundredAndTwentyEightPixelStepBeforeTheTarget() {
        var wall = new Bounds(50, -8, 1, 16);
        var behind = target(2, Faction.ENEMY, 80);
        var projectile = fastShot();
        var stopped = projectile.step(List.of(wall), List.of(behind));
        assertEquals(Status.WALL, stopped.status());
        assertEquals(new Point(49, 0), stopped.to());
        assertNull(stopped.hit());
        assertEquals(40, behind.health().current());
        assertNull(projectile.step(List.of(), List.of(behind)).hit());
        var open = fastShot().step(List.of(), List.of(behind));
        assertEquals(Status.TARGET, open.status());
        assertEquals(new Point(79, 0), open.to());
        assertEquals(22, behind.health().current());
    }

    @Test
    void hitsTheFirstHostileNotTheFirstListedTargetAndDoesNotHitTwice() {
        var closest = target(2, Faction.ENEMY, 28);
        var ally = target(3, Faction.PLAYER, 16);
        var farther = target(4, Faction.ENEMY, 44);
        var projectile = fastShot();
        var victims = List.of(farther, ally, closest);
        var first = projectile.step(List.of(), victims);
        assertEquals(Status.TARGET, first.status());
        assertEquals(2, first.hit().targetId());
        assertEquals(22, closest.health().current());
        assertEquals(40, ally.health().current());
        assertEquals(40, farther.health().current());
        assertNull(projectile.step(List.of(), victims).hit());
        assertEquals(22, closest.health().current());
    }

    @Test
    void wallsWinTiesAndShotsExpireWithoutRepeatedImpact() {
        var target = target(2, Faction.ENEMY, 30);
        assertEquals(Status.WALL, fastShot().step(List.of(new Bounds(30, -5, 1, 10)), List.of(target)).status());
        var projectile = fastShot();
        assertEquals(Status.FLYING, projectile.step(List.of(), List.of()).status());
        assertEquals(Status.FLYING, projectile.step(List.of(), List.of()).status());
        var expired = projectile.step(List.of(), List.of());
        assertEquals(Status.EXPIRED, expired.status());
        assertEquals(new Point(384, 0), expired.to());
        assertEquals(expired.to(), projectile.step(List.of(), List.of(target)).to());
        assertEquals(40, target.health().current());
    }
}

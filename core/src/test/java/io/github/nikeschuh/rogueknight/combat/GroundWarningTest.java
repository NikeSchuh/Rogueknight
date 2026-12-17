package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Ranges;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class GroundWarningTest {
    private Target target(long id, double x, double y) {
        return new Target(id, Faction.PLAYER, new Bounds(x - 1, y - 1, 2, 2), new ResourcePool(30),
            new Defense(0, Map.of()));
    }

    @Test
    void testStrikeMatchesWarnedFootprintAtZeroCountdownForAllThreeShapes() {
        var home = new Point(0, 0);
        var aim = new Point(24, 0);
        var dir = new Direction(1, 0);
        var enemy = new Attacker(1, Faction.ENEMY, CombatAttributes.ROWAN_BASE);
        var profile = new Profile(9, Map.of());
        for (GroundFootprint footprint : List.of(
            new GroundFootprint.Wedge(new SwordArc(0, 0, dir, 34, Math.toRadians(45)), List.of()),
            new GroundFootprint.Circle(aim, 12),
            new GroundFootprint.Lane(home, dir, 46, 8, List.of()))) {
            var brain = new EnemyBrain(new EnemyPerception(home, new Ranges(80, 40, 100)), new Timing(4, 2, 3), 30);
            var inside = target(2, 24, 2);
            var outside = target(3, 10, 15);
            assertTrue(footprint.reaches(inside.hurtbox()));
            assertFalse(footprint.reaches(outside.hurtbox()));
            var candidates = List.of(inside, outside);
            for (int countdown = 4; countdown > 0; countdown--) {
                var warning = brain.step(home, aim, false, List.of());
                assertEquals(countdown, warning.ticksUntilContact());
                assertEquals(aim, warning.lockedAim());
                assertFalse(warning.contact());
                assertTrue(brain.resolveGround(enemy, profile, footprint, candidates).isEmpty());
            }
            var impact = brain.step(home, new Point(25, 16), false, List.of());
            assertEquals(0, impact.ticksUntilContact());
            assertEquals(aim, impact.lockedAim(), "impact uses the aim frozen at warning time");
            assertTrue(impact.contact());
            var hits = brain.resolveGround(enemy, profile, footprint, candidates);
            assertEquals(1, hits.size());
            assertEquals(2L, hits.get(0).targetId());
            assertEquals(21, inside.health().current());
            assertEquals(30, outside.health().current());
        }
    }

    @Test
    void wallClipsBothForwardWarningsButCircleStaysAtItsGroundMark() {
        var origin = new Point(0, 0);
        var dir = new Direction(1, 0);
        var wall = new Bounds(12, -5, 5, 10);
        var wedge = new GroundFootprint.Wedge(new SwordArc(0, 0, dir, 34, Math.toRadians(45)), List.of(wall));
        var lane = new GroundFootprint.Lane(origin, dir, 46, 8, List.of(wall));
        var circle = new GroundFootprint.Circle(new Point(24, 0), 12);
        assertTrue(wedge.contains(10, 0));
        assertTrue(lane.contains(10, 0));
        assertFalse(wedge.contains(24, 0));
        assertFalse(lane.contains(24, 0));
        assertTrue(circle.contains(24, 0));
        assertFalse(circle.contains(10, 0));
    }
}

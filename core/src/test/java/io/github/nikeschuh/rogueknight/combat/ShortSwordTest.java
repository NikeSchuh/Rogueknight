package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class ShortSwordTest {
    private Target target(long id, double x, double y) {
        return new Target(id, Faction.ENEMY, new Bounds(x - 3, y - 3, 6, 6), new ResourcePool(100),
            new Defense(0, Map.of()));
    }

    @Test
    void targetBehindWallIsNotHitWhileTheSameTargetIsInRangeWithoutTheWall() {
        var attack = new AttackState();
        assertTrue(attack.start(new Timing(1, 5, 1)));
        assertTrue(attack.step());
        var rowan = new Attacker(1, Faction.PLAYER, CombatAttributes.ROWAN_BASE);
        var behind = target(2, 30, 0);
        var beside = target(3, 24, 15);
        var arc = ShortSword.arc(0, 0, new Direction(39, 0));
        var wall = new Bounds(12, -5, 5, 10);
        var hit = HitDetection.resolveArc(attack, rowan, ShortSword.DAMAGE, arc, List.of(wall), List.of(behind, beside));
        assertEquals(1, hit.size());
        assertEquals(3L, hit.get(0).targetId());
        assertEquals(100, behind.health().current());
        assertEquals(76, beside.health().current());
        assertEquals(12, arc.visibleRadius(new Direction(1, 0), List.of(wall)));

        var nowExposed = HitDetection.resolveArc(attack, rowan, ShortSword.DAMAGE, arc, List.of(), List.of(behind, beside));
        assertEquals(1, nowExposed.size());
        assertEquals(2L, nowExposed.get(0).targetId());
        assertEquals(76, behind.health().current());
    }

    @Test
    void arcFollowsContinuousAimAndRejectsTargetsBehindOutsideAngleOrPastReach() {
        var arc = ShortSword.arc(10, 10, new Direction(3, 4));
        assertTrue(arc.reaches(target(2, 28, 34).hurtbox(), List.of()));
        assertFalse(arc.reaches(target(2, 3, 0).hurtbox(), List.of()));
        assertFalse(arc.reaches(target(2, 36, 0).hurtbox(), List.of()));
        assertFalse(arc.reaches(target(2, 34, 42).hurtbox(), List.of()));
        assertFalse(arc.reaches(target(2, 28, 34).hurtbox(), List.of(new Bounds(17, 18, 8, 3))));
    }

    @Test
    void bothVitalityAndAgilityIncreaseSwordDamageIndependently() {
        assertEquals(24, DamageFormula.resolve(ShortSword.DAMAGE, new Values(10, 10, 10, 10), 0));
        assertEquals(27, DamageFormula.resolve(ShortSword.DAMAGE, new Values(15, 10, 10, 10), 0));
        assertEquals(28, DamageFormula.resolve(ShortSword.DAMAGE, new Values(10, 15, 10, 10), 0));
        assertEquals(31, DamageFormula.resolve(ShortSword.DAMAGE, new Values(15, 15, 10, 10), 0));
    }
}

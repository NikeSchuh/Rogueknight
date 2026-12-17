package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Ranges;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.EnemyBrain.State.*;
import static org.junit.jupiter.api.Assertions.*;

final class EnemyBrainTest {
    private final Point home = new Point(0, 0);
    private final Point close = new Point(20, 0);
    private final EnemyBrain brain = new EnemyBrain(new EnemyPerception(home, new Ranges(80, 40, 100)),
        new Timing(4, 2, 3), 30);

    @Test
    void transitionsFromIdleToPursuitThenLocksAimThroughExecuteAndRecovery() {
        assertEquals(IDLE, brain.step(home, null, false, List.of()).state());
        assertEquals(PURSUE, brain.step(home, new Point(45, 0), false, List.of()).state());
        assertEquals(TELEGRAPH, brain.step(home, close, false, List.of()).state());
        var moved = new Point(0, 22);
        for (int i = 0; i < 3; i++) {
            var decision = brain.step(home, moved, false, List.of());
            assertEquals(TELEGRAPH, decision.state());
            assertEquals(close, decision.lockedAim());
        }
        var execute = brain.step(home, moved, false, List.of());
        assertTrue(execute.contact());
        assertEquals(EXECUTE, execute.state());
        assertEquals(close, execute.lockedAim());
        assertFalse(brain.step(home, moved, false, List.of()).contact());
        for (int i = 0; i < 3; i++) assertEquals(RECOVER, brain.step(home, moved, false, List.of()).state());
        assertEquals(IDLE, brain.step(home, moved, false, List.of()).state());
    }

    @Test
    void staggerDuringTelegraphCancelsTheHitAndDoesNotResumeOldStartup() {
        assertEquals(TELEGRAPH, brain.step(home, close, false, List.of()).state());
        assertEquals(TELEGRAPH, brain.step(home, close, false, List.of()).state());
        assertTrue(brain.impact(25, 0));
        var attacker = new HitDetection.Attacker(2, Faction.ENEMY, CombatAttributes.ROWAN_BASE);
        var target = new HitDetection.Target(1, Faction.PLAYER, new Bounds(16, -5, 8, 10),
            new ResourcePool(100), new DamageFormula.Defense(0, Map.of()));
        var arc = ShortSword.arc(0, 0, new SwordArc.Direction(1, 0));
        for (int i = 0; i < StaggerMeter.STUN_TICKS; i++) {
            var decision = brain.step(home, close, false, List.of());
            assertEquals(RECOVER, decision.state());
            assertNull(decision.lockedAim());
            assertFalse(decision.contact());
            assertTrue(brain.resolveArc(attacker, new DamageFormula.Profile(20, Map.of()), arc, List.of(),
                List.of(target)).isEmpty());
        }
        assertEquals(100, target.health().current());
        assertEquals(TELEGRAPH, brain.step(home, close, false, List.of()).state());
        for (int i = 0; i < 3; i++) assertFalse(brain.step(home, close, false, List.of()).contact());
        assertTrue(brain.step(home, close, false, List.of()).contact());
    }

    @Test
    void hearingOnlyInvestigatesAndLeashUsesHomeAsDestination() {
        var wall = new Bounds(10, -5, 5, 10);
        assertEquals(IDLE, brain.step(home, close, false, List.of(wall)).state());
        assertEquals(PURSUE, brain.step(home, close, true, List.of(wall)).state());
        var rejected = brain.step(new Point(90, 0), new Point(110, 0), true, List.of());
        assertEquals(PURSUE, rejected.state());
        assertEquals(home, rejected.destination());
        assertNull(rejected.lockedAim());
    }
}

package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.DefeatLifecycle.Defeated;
import io.github.nikeschuh.rogueknight.combat.DefeatLifecycle.Despawned;
import io.github.nikeschuh.rogueknight.combat.DefeatLifecycle.RewardGranted;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel.PHYSICAL;
import static io.github.nikeschuh.rogueknight.combat.DefeatLifecycle.Disposition.ENEMY;
import static io.github.nikeschuh.rogueknight.combat.DefeatLifecycle.Disposition.PLAYER;
import static org.junit.jupiter.api.Assertions.*;

final class DefeatLifecycleTest {
    private AttackState activeAttack() {
        var attack = new AttackState();
        assertTrue(attack.start(new Timing(1, 2, 1)));
        assertTrue(attack.step());
        return attack;
    }

    @Test
    void sameTickLethalHitsYieldOneDefeatOneKillAndOneDelayedDespawn() {
        var lifecycle = new DefeatLifecycle();
        var box = new Bounds(0, 0, 16, 16);
        var target = new Target(3, Faction.ENEMY, box, new ResourcePool(10), new Defense(0, Map.of()));
        var attackerA = new Attacker(1, Faction.PLAYER, CombatAttributes.ROWAN_BASE);
        var attackerB = new Attacker(2, Faction.PLAYER, CombatAttributes.ROWAN_BASE);
        var profile = new Profile(12, Map.of());

        lifecycle.step();
        // Both independently active strikes would be lethal; the two resolutions share this same tick.
        var first = HitDetection.resolve(activeAttack(), attackerA, profile, box, List.of(target));
        var second = HitDetection.resolve(activeAttack(), attackerB, profile, box, List.of(target));
        assertEquals(List.of(new Hit(3, PHYSICAL, 10, true)), first);
        assertTrue(second.isEmpty());
        assertTrue(lifecycle.observe(attackerA.id(), first.get(0), ENEMY));
        assertFalse(lifecycle.observe(attackerB.id(), first.get(0), ENEMY), "duplicate lethal report");
        assertEquals(List.of(new Defeated(3, 1), new RewardGranted(3, 1)), lifecycle.drainEvents());
        assertEquals(1, lifecycle.kills(1));
        assertEquals(0, lifecycle.kills(2));
        assertEquals(0, target.health().current());

        for (int i = 0; i < DefeatLifecycle.ENEMY_DESPAWN_TICKS - 1; i++) lifecycle.step();
        assertFalse(lifecycle.despawned(3));
        assertTrue(lifecycle.drainEvents().isEmpty());
        lifecycle.step();
        assertTrue(lifecycle.despawned(3));
        assertEquals(List.of(new Despawned(3)), lifecycle.drainEvents());
        lifecycle.step();
        assertFalse(lifecycle.observe(1, first.get(0), ENEMY));
        assertTrue(lifecycle.drainEvents().isEmpty());
    }

    @Test
    void distinctTargetsEachAwardOneKillButPlayerDefeatDoesNotRewardOrDespawn() {
        var lifecycle = new DefeatLifecycle();
        assertFalse(lifecycle.observe(9, new Hit(3, PHYSICAL, 5), ENEMY));
        assertTrue(lifecycle.observe(9, new Hit(3, PHYSICAL, 5, true), ENEMY));
        assertTrue(lifecycle.observe(9, new Hit(4, PHYSICAL, 8, true), ENEMY));
        assertTrue(lifecycle.observe(8, new Hit(1, PHYSICAL, 2, true), PLAYER));
        assertEquals(2, lifecycle.kills(9));
        assertEquals(0, lifecycle.kills(8));
        assertEquals(List.of(new Defeated(3, 9), new RewardGranted(3, 9),
            new Defeated(4, 9), new RewardGranted(4, 9), new Defeated(1, 8)), lifecycle.drainEvents());
        for (int i = 0; i < DefeatLifecycle.ENEMY_DESPAWN_TICKS; i++) lifecycle.step();
        assertEquals(List.of(new Despawned(3), new Despawned(4)), lifecycle.drainEvents());
        assertFalse(lifecycle.despawned(1));
    }
    @Test
    void attemptResetClearsDefeatsAndTimersButDoesNotPayTwice() {
        var lifecycle = new DefeatLifecycle();
        var kill = new Hit(3, PHYSICAL, 10, true);
        var death = new Hit(1, PHYSICAL, 8, true);
        assertTrue(lifecycle.observe(1, kill, ENEMY));
        assertTrue(lifecycle.observe(3, death, PLAYER));
        lifecycle.resetAttempt();
        assertFalse(lifecycle.defeated(1));
        assertFalse(lifecycle.defeated(3));
        for (int i = 0; i < DefeatLifecycle.ENEMY_DESPAWN_TICKS; i++) lifecycle.step();
        assertTrue(lifecycle.drainEvents().isEmpty());
        assertTrue(lifecycle.observe(1, kill, ENEMY));
        assertEquals(List.of(new Defeated(3, 1)), lifecycle.drainEvents());
        assertEquals(1, lifecycle.kills(1));
        assertTrue(lifecycle.observe(3, death, PLAYER), "Rowan can die again");
    }

    @Test
    void resumedRunCanDespawnAnEnemyWithoutReissuingItsSavedReward() {
        var lifecycle = new DefeatLifecycle();
        assertTrue(lifecycle.observe(1, new Hit(3, PHYSICAL, 10, true), ENEMY, () -> false));
        assertEquals(List.of(new Defeated(3, 1)), lifecycle.drainEvents());
        assertEquals(0, lifecycle.kills(1));
    }
}

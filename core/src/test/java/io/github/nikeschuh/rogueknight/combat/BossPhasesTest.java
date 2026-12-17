package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.BossPhases.Cleared;
import io.github.nikeschuh.rogueknight.combat.BossPhases.PhaseEntered;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class BossPhasesTest {
    @Test
    void largeCombatHitCrossesTwoThresholdsWithoutLandingOnEither() {
        var boss = new BossPhases(7, 100, List.of(60, 35));
        var events = new ArrayList<BossPhases.Event>();
        var hp = new ResourcePool(100);
        var bounds = new Bounds(2, 2, 10, 10);
        var target = new Target(7, Faction.ENEMY, bounds, hp, new Defense(0, Map.of()), () -> false,
            hit -> events.addAll(boss.observeHealth(hp.current())));
        var attacker = new Attacker(1, Faction.PLAYER, CombatAttributes.ROWAN_BASE);
        var swing = new AttackState();
        swing.start(new AttackState.Timing(1, 1, 1));
        swing.step();
        var hits = HitDetection.resolve(swing, attacker, new Profile(71, Map.of()), bounds, List.of(target));
        assertEquals(1, hits.size());
        assertEquals(29, hp.current());
        assertEquals(List.of(new PhaseEntered(7, 2, 60), new PhaseEntered(7, 3, 35)), events);
        assertEquals(3, boss.phase());
    }

    @Test
    void exactThresholdTriggersOnceEvenAfterHealing() {
        var boss = new BossPhases(7, 100, List.of(50));
        assertTrue(boss.observeHealth(51).isEmpty());
        assertEquals(List.of(new PhaseEntered(7, 2, 50)), boss.observeHealth(50));
        assertTrue(boss.observeHealth(70).isEmpty());
        assertTrue(boss.observeHealth(49).isEmpty());
        assertEquals(2, boss.phase());
    }

    @Test
    void lethalHitSkipsUnstartedPhasesAndClearIsTerminal() {
        var boss = new BossPhases(7, 100, List.of(60, 30));
        assertEquals(List.of(new Cleared(7)), boss.observeHealth(0));
        assertTrue(boss.observeHealth(0).isEmpty());
        assertTrue(boss.observeHealth(22).isEmpty());
        assertTrue(boss.cleared());
        assertEquals(1, boss.phase());
    }

    @Test
    void thresholdsMustBeUniqueDescendingAndInsideHealthRange() {
        assertThrows(IllegalArgumentException.class, () -> new BossPhases(7, 100, List.of(40, 60)));
        assertThrows(IllegalArgumentException.class, () -> new BossPhases(7, 100, List.of(60, 60)));
        assertThrows(IllegalArgumentException.class, () -> new BossPhases(7, 100, List.of(100)));
        assertThrows(IllegalArgumentException.class, () -> new BossPhases(7, 100, List.of(0)));
    }
}

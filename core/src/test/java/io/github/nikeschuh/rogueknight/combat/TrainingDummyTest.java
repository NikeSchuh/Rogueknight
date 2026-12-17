package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.*;
import static io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel.*;
import static org.junit.jupiter.api.Assertions.*;

final class TrainingDummyTest {
    private static final Bounds BOX = new Bounds(4, 8, 12, 12);
    private static final Attacker ROWAN = new Attacker(1, Faction.PLAYER, CombatAttributes.ROWAN_BASE);

    private void hit(TrainingDummy dummy, Profile profile) {
        var attack = new AttackState();
        assertTrue(attack.start(new Timing(1, 2, 1)));
        assertTrue(attack.step());
        HitDetection.resolve(attack, ROWAN, profile, BOX, List.of(dummy.target()));
    }

    @Test
    void reportsTheActualDamageContributionsAndEachDefenseStage() {
        var dummy = new TrainingDummy(40, BOX, 150, new Defense(100, Map.of(PHYSICAL, 25)));
        hit(dummy, ShortSword.DAMAGE);
        var detail = dummy.lastHit().breakdown();
        assertEquals(10, detail.base());
        assertEquals(Map.of(VITALITY, 6.0, AGILITY, 8.0), detail.scaling());
        assertEquals(24, detail.raw());
        assertEquals(0.5, detail.armorReduction());
        assertEquals(25, detail.resistancePercent());
        assertEquals(9, detail.damage());
        assertEquals(9, dummy.lastHit().hit().healthLost());
        assertEquals(141, dummy.health().current());
    }

    @Test
    void canTuneAndResetAfterDefeatWithoutLosingConfiguredResistances() {
        var dummy = new TrainingDummy(40, BOX, 12, new Defense(0, Map.of(FIRE, 25)));
        hit(dummy, ShortSword.DAMAGE);
        assertEquals(24, dummy.lastHit().breakdown().damage());
        assertEquals(12, dummy.lastHit().hit().healthLost());
        assertTrue(dummy.lastHit().hit().defeated());

        dummy.cycleDefense();
        assertEquals(TrainingDummy.Mode.ARMORED, dummy.mode());
        assertEquals(100, dummy.defense().armor());
        assertEquals(0, dummy.lastHit().breakdown().armorReduction(), "Last hit is not retroactively changed");
        dummy.reset();
        assertNull(dummy.lastHit());
        assertEquals(12, dummy.health().current());
        assertEquals(100, dummy.defense().armor());
        hit(dummy, new Profile(FIRE, 8, Map.of()));
        assertEquals(6, dummy.lastHit().hit().healthLost());
        assertEquals(25, dummy.lastHit().breakdown().resistancePercent());

        dummy.cycleDefense();
        assertEquals(-50, dummy.defense().resistanceFor(PHYSICAL));
        assertEquals(25, dummy.defense().resistanceFor(FIRE));
        dummy.cycleDefense();
        assertEquals(new Defense(0, Map.of(FIRE, 25)), dummy.defense());
    }
}

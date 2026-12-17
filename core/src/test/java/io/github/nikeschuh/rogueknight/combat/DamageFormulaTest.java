package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.*;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind.PASSIVE;
import static org.junit.jupiter.api.Assertions.*;

final class DamageFormulaTest {
    @Test
    void addsBothEffectiveAttributeContributionsBeforeArmor() {
        var attributes = new CombatAttributes(new Values(50, 8, 8, 50));
        attributes.put(new Source(PASSIVE, new ContentId("rogueknight:passive/demo")), Map.of(FAITH, 4));
        var both = new Profile(12, Map.of(AGILITY, 0.5, FAITH, 1.5));
        assertEquals(34, DamageFormula.resolve(both, attributes.effective(), 0)); // 12 + 4 + 18
        assertEquals(17, DamageFormula.resolve(both, attributes.effective(), 100));
        assertEquals(8, DamageFormula.resolve(new Profile(12, Map.of(AGILITY, 0.5)), attributes.effective(), 100));
        assertEquals(15, DamageFormula.resolve(new Profile(12, Map.of(FAITH, 1.5)), attributes.effective(), 100));
    }

    @Test
    void armorHasDiminishingReturnsAndStopsReducingAtSeventyFivePercent() {
        var hit = new Profile(40, Map.of());
        assertEquals(40, DamageFormula.resolve(hit, CombatAttributes.ROWAN_BASE, 0));
        assertEquals(20, DamageFormula.resolve(hit, CombatAttributes.ROWAN_BASE, 100));
        assertTrue(DamageFormula.armorReduction(299) < 0.75);
        assertEquals(0.75, DamageFormula.armorReduction(300));
        assertEquals(10, DamageFormula.resolve(hit, CombatAttributes.ROWAN_BASE, 300));
        assertEquals(10, DamageFormula.resolve(hit, CombatAttributes.ROWAN_BASE, Integer.MAX_VALUE));
    }

    @Test
    void onlyPositiveRawDamageReceivesTheMinimum() {
        assertEquals(1, DamageFormula.resolve(new Profile(0.1, Map.of()), CombatAttributes.ROWAN_BASE, 300));
        assertEquals(1, DamageFormula.resolve(new Profile(1, Map.of()), CombatAttributes.ROWAN_BASE, 300));
        assertEquals(0, DamageFormula.resolve(new Profile(0, Map.of(FAITH, 1.0)), new Values(0, 0, 0, 0), 300));
        assertEquals(0, DamageFormula.resolve(new Profile(0, Map.of()), CombatAttributes.ROWAN_BASE, 0));
    }

    @Test
    void rejectsInvalidInputsAndKeepsLargeHitsInRange() {
        assertThrows(IllegalArgumentException.class, () -> new Profile(-1, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new Profile(Double.NaN, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1, Map.of(AGILITY, Double.POSITIVE_INFINITY)));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1, Map.of(AGILITY, -0.5)));
        assertThrows(IllegalArgumentException.class, () -> DamageFormula.armorReduction(-1));
        var input = new EnumMap<Attribute, Double>(Attribute.class);
        input.put(TECH, Double.MAX_VALUE);
        var hit = new Profile(1, input);
        input.clear();
        assertEquals(Integer.MAX_VALUE, DamageFormula.resolve(hit, CombatAttributes.ROWAN_BASE, 300));
    }
}

package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.AGILITY;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind.EQUIPMENT;
import static org.junit.jupiter.api.Assertions.*;

final class DerivedCombatStatsTest {
    @Test
    void zeroEffectiveAttributesPreserveSafeMinimumsAndAPlayableMaximumDrawTime() {
        var attributes = CombatAttributes.forRowan();
        attributes.put(new Source(EQUIPMENT, new ContentId("rogueknight:slot/body")),
            Map.of(AGILITY, -50, CombatAttributes.Attribute.VITALITY, -50));
        assertEquals(new DerivedCombatStats(50, 0, 80.0, 30, 28, 60, 30, 38), DerivedCombatStats.from(attributes.effective()));
    }

    @Test
    void independentCapsApplyAtTheirBoundariesAndRemainSafeAtIntegerMax() {
        var justBelowResistance = DerivedCombatStats.from(new Values(29, 29, 0, 0));
        assertEquals(58, justBelowResistance.staggerResistancePercent());
        assertEquals(126.4, justBelowResistance.movePixelsPerSecond(), 1e-9);
        assertEquals(16, justBelowResistance.bowDrawTicks());
        assertEquals(new DerivedCombatStats(200, 60, 128.0, 15, 8, 30, 10, 48), DerivedCombatStats.from(new Values(30, 30, 0, 0)));
        assertEquals(245, DerivedCombatStats.from(new Values(39, 30, 0, 0)).maxHealth());
        var capped = new DerivedCombatStats(250, 60, 128.0, 15, 8, 30, 10, 48);
        assertEquals(capped, DerivedCombatStats.from(new Values(40, 30, 0, 0)));
        assertEquals(capped, DerivedCombatStats.from(new Values(Integer.MAX_VALUE, Integer.MAX_VALUE, 0, 0)));
    }

    @Test
    void movementUsesLiveAgilityAndKeepsExistingStarterSpeed() {
        var attributes = CombatAttributes.forRowan();
        var play = new PlaySimulation(null, 0, 0, (facing, moved) -> {}, attributes);
        assertEquals(new DerivedCombatStats(100, 20, 96.0, 25, 28, 60, 30, 38), DerivedCombatStats.from(attributes.effective()));
        for (int i = 0; i < 60; i++) play.step(1, 0);
        assertEquals(96, play.x(), 1e-7);
        var boots = new Source(EQUIPMENT, new ContentId("rogueknight:slot/boots"));
        attributes.put(boots, Map.of(AGILITY, 75));
        for (int i = 0; i < 60; i++) play.step(1, 0);
        assertEquals(224, play.x(), 1e-7);
        attributes.remove(boots);
        for (int i = 0; i < 60; i++) play.step(1, 0);
        assertEquals(320, play.x(), 1e-7);
    }
}

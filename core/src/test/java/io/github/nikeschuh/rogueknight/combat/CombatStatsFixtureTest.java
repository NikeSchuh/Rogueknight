package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

final class CombatStatsFixtureTest {
    @Test
    void displaysBeforeAndAfterAndRemovingTheModifiersRestoresTheBaseline() {
        var c = CombatStatsFixture.compare();
        assertEquals(new Values(10, 10, 10, 10), c.beforeAttributes());
        assertEquals(new Values(10, 10, 16, 18), c.afterAttributes());
        assertEquals(c.before(), c.restored());
        assertEquals(new DerivedCombatStats(100, 20, 96.0, 25, 28, 60, 30, 38), c.before());
        assertEquals(new DerivedCombatStats(100, 20, 96.0, 25, 40, 78, 46, 30), c.after());
        var output = new ByteArrayOutputStream();
        try (var stream = new PrintStream(output, false, StandardCharsets.UTF_8)) {
            CombatStatsFixture.display(stream, c);
        }
        String report = output.toString(StandardCharsets.UTF_8).replaceAll("[ \\t]+", " ");
        assertTrue(report.contains("Spell power 28 40"));
        assertTrue(report.contains("Focus capacity 60 78"));
        assertTrue(report.contains("Device power 30 46"));
        assertTrue(report.contains("Trap recovery (ticks) 38 30"));
    }

    @Test
    void faithAndTechHaveSeparateEffectsAndSaturateSafely() {
        var faithOnly = DerivedCombatStats.from(new Values(10, 10, Integer.MAX_VALUE, 0));
        assertEquals(88, faithOnly.spellPower());
        assertEquals(150, faithOnly.focusCapacity());
        assertEquals(10, faithOnly.devicePower());
        assertEquals(48, faithOnly.trapRecoveryTicks());
        var techOnly = DerivedCombatStats.from(new Values(10, 10, 0, Integer.MAX_VALUE));
        assertEquals(8, techOnly.spellPower());
        assertEquals(30, techOnly.focusCapacity());
        assertEquals(90, techOnly.devicePower());
        assertEquals(12, techOnly.trapRecoveryTicks());
        assertEquals(13, DerivedCombatStats.from(new Values(10, 10, 0, 35)).trapRecoveryTicks());
        assertEquals(12, DerivedCombatStats.from(new Values(10, 10, 0, 36)).trapRecoveryTicks());
    }
}

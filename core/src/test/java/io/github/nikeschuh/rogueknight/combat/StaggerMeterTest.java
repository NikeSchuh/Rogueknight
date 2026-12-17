package io.github.nikeschuh.rogueknight.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class StaggerMeterTest {
    @Test
    void sustainedWeakImpactsCannotRefreshStunOrBankItDuringGrace() {
        var meter = new StaggerMeter();
        int maxConsecutiveStunned = 0;
        int streak = 0;
        int starts = 0;
        int previousStart = -100;
        for (int tick = 0; tick < 300; tick++) {
            meter.step();
            if (meter.impact(8, 20)) {
                if (starts > 0) assertEquals(42, tick - previousStart);
                starts++;
                previousStart = tick;
            }
            if (meter.stunned()) maxConsecutiveStunned = Math.max(maxConsecutiveStunned, ++streak);
            else streak = 0;
            if (meter.inGrace()) assertEquals(0, meter.buildupPoints());
        }
        assertTrue(starts > 1);
        assertEquals(15, maxConsecutiveStunned);
    }

    @Test
    void graceNeverPreventsHealthDamageAndExpiresWithoutRetainingBuildup() {
        var meter = new StaggerMeter();
        var health = new ResourcePool(1000);
        assertTrue(meter.impact(25, 20));
        for (int i = 0; i < 15; i++) meter.step();
        assertEquals(24, meter.graceRemaining());
        for (int tick = 0; tick < 24; tick++) {
            assertTrue(meter.inGrace());
            assertEquals(3, health.drain(3));
            assertFalse(meter.impact(3, 20));
            meter.step();
        }
        assertFalse(meter.inGrace());
        assertEquals(928, health.current());
        assertEquals(0, meter.buildupPoints());
        assertTrue(meter.impact(Integer.MAX_VALUE, 20));
    }

    @Test
    void resistanceReducesBuildupAndQuietTicksDecayIt() {
        var meter = new StaggerMeter();
        assertFalse(meter.impact(10, 60));
        assertEquals(4.0, meter.buildupPoints());
        for (int i = 0; i < 30; i++) meter.step();
        assertEquals(4.0, meter.buildupPoints());
        for (int i = 0; i < 10; i++) meter.step();
        assertEquals(0, meter.buildupPoints());
        assertFalse(meter.impact(0, 20));
        assertFalse(meter.impact(99, 100));
    }
}

package io.github.nikeschuh.rogueknight.access;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CameraImpulseTest {
    private static final CameraShake.Offset REST = new CameraShake.Offset(0, 0);

    @Test
    void onlyHeavyLandedImpactsOrKnockoutsKickTheCamera() {
        var shake = new CameraShake();
        assertFalse(shake.kickHeavy(40, 0, true, -1, 0));
        assertFalse(shake.kickHeavy(40, 7, false, -1, 0));
        assertEquals(REST, shake.offset(40, 1));
        assertTrue(shake.kickHeavy(40, 8, false, -2, 0));
        assertEquals(new CameraShake.Offset(-4, 0), shake.offset(40, 1));
        var afterWeakHit = shake.offset(42, 1);
        assertFalse(shake.kickHeavy(42, 5, false, 1, 0));
        assertEquals(afterWeakHit, shake.offset(42, 1));
        assertTrue(shake.kickHeavy(43, 1, true, 0, 8));
        assertEquals(new CameraShake.Offset(0, 5), shake.offset(43, 1));
    }

    @Test
    void strengthAndDurationAreBoundedAndScreenResetRemovesTheOldImpulse() {
        var shake = new CameraShake();
        assertTrue(shake.kickHeavy(100, 19, false, 3, 4));
        assertEquals(REST, shake.offset(99, 1));
        assertEquals(new CameraShake.Offset(3, 4), shake.offset(100, 1));
        assertEquals(new CameraShake.Offset(2, 2), shake.offset(100, .5f));
        for (long tick = 100; tick < 111; tick++) {
            assertEquals(REST, shake.offset(tick, 0));
            var full = shake.offset(tick, 1);
            assertEquals(full, shake.offset(tick, 2));
            assertTrue(Math.abs(full.x()) <= 5 && Math.abs(full.y()) <= 5);
        }
        assertEquals(REST, shake.offset(111, 1));
        shake.clear();
        assertEquals(REST, shake.offset(100, 1));
        assertEquals(REST, shake.offset(0, 1));
        assertTrue(shake.kickHeavy(0, 10, false, 1, 0));
        assertEquals(new CameraShake.Offset(4, 0), shake.offset(0, 1));
    }

    @Test
    void coincidentImpactsKeepTheStrongestRatherThanStackingOrNeedingARandomDirection() {
        var shake = new CameraShake();
        assertTrue(shake.kickHeavy(20, 8, false, 0, 0));
        assertEquals(new CameraShake.Offset(4, 0), shake.offset(20, 1));
        assertTrue(shake.kickHeavy(20, 13, false, 0, -4));
        assertFalse(shake.kickHeavy(20, 100, false, 1, 0));
        assertFalse(shake.kickHeavy(19, 100, false, 1, 0));
        assertEquals(new CameraShake.Offset(0, -5), shake.offset(20, 1));
    }
}

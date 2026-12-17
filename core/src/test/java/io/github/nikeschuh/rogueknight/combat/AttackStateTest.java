package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.combat.AttackState.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

final class AttackStateTest {
    @Test
    void startupCanCancelOnItsLastTickWithoutLeavingAContactBehind() {
        var attack = new AttackState();
        assertTrue(attack.start(new Timing(3, 2, 4)));
        assertEquals(STARTUP, attack.phase());
        assertFalse(attack.step());
        assertFalse(attack.step());
        assertTrue(attack.canCancel());
        assertTrue(attack.cancelBeforeContact());
        assertEquals(READY, attack.phase());
        for (int i = 0; i < 10; i++) assertFalse(attack.step());
        assertTrue(attack.start(new Timing(3, 2, 4)));
    }

    @Test
    void activeAndRecoveryRemainLockedThroughTheFullFinalTick() {
        var attack = new AttackState();
        var timing = new Timing(2, 3, 2);
        assertTrue(attack.start(timing));
        assertFalse(attack.step());
        assertTrue(attack.step());
        assertEquals(ACTIVE, attack.phase());
        assertFalse(attack.cancelBeforeContact());
        assertFalse(attack.start(timing));
        assertFalse(attack.step());
        assertFalse(attack.step());
        assertEquals(ACTIVE, attack.phase());
        assertFalse(attack.step());
        assertEquals(RECOVERY, attack.phase());
        assertFalse(attack.start(timing));
        assertFalse(attack.cancelBeforeContact());
        assertFalse(attack.step());
        assertEquals(RECOVERY, attack.phase());
        assertFalse(attack.step());
        assertEquals(READY, attack.phase());
        assertTrue(attack.start(timing));
    }

    @Test
    void convertsAuthoredMillisecondsUsingCumulativeBoundaries() {
        assertEquals(new Timing(11, 6, 11), Timing.fromMillis(180, 100, 180));
        assertEquals(new Timing(1, 1, 1), Timing.fromMillis(1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Timing(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Timing(Integer.MAX_VALUE, 1, 1));
    }
}

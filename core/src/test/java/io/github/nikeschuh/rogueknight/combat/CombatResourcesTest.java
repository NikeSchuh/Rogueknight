package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.combat.CombatResources.Payment.*;
import static org.junit.jupiter.api.Assertions.*;

final class CombatResourcesTest {
    private CombatResources rowan() {
        return new CombatResources(DerivedCombatStats.from(CombatAttributes.ROWAN_BASE));
    }

    @Test
    void poolSpendingDrainingAndRecoveryClampWithoutWrapping() {
        var pool = new ResourcePool(25);
        assertFalse(pool.trySpend(26));
        assertEquals(25, pool.current());
        assertTrue(pool.trySpend(7));
        assertEquals(18, pool.drain(Integer.MAX_VALUE));
        assertEquals(0, pool.current());
        assertEquals(25, pool.recover(Integer.MAX_VALUE));
        assertEquals(0, pool.recover(1));
        assertThrows(IllegalArgumentException.class, () -> pool.recover(-1));
        assertThrows(IllegalArgumentException.class, () -> pool.trySpend(-1));
    }

    @Test
    void presenceOfBothCostsDoesNotCausePartialPayment() {
        var pools = rowan();
        pools.stamina().drain(90);
        assertEquals(NOT_ENOUGH_STAMINA, pools.tryPay(new Cost(17, 11)));
        assertEquals(60, pools.focus().current());
        assertEquals(10, pools.stamina().current());
        assertEquals(NOT_ENOUGH_FOCUS, pools.tryPay(new Cost(70, 1)));
        assertEquals(10, pools.stamina().current());
        assertEquals(PAID, pools.tryPay(new Cost(60, 10)));
        assertEquals(0, pools.focus().current());
        assertEquals(0, pools.stamina().current());
        assertEquals(100, pools.health().drain(200));
        assertEquals(NO_HEALTH, pools.tryPay(new Cost(0, 0)));
    }

    @Test
    void capacityChangesDoNotHealOrRefillAndQuietTicksRecoverOnlyFocusAndStamina() {
        var pools = rowan();
        pools.syncCapacity(DerivedCombatStats.from(new Values(40, 10, 40, 10)));
        assertEquals(250, pools.health().capacity());
        assertEquals(100, pools.health().current());
        assertEquals(150, pools.focus().capacity());
        assertEquals(60, pools.focus().current());
        pools.syncCapacity(DerivedCombatStats.from(new Values(0, 10, 0, 10)));
        assertEquals(50, pools.health().current());
        assertEquals(30, pools.focus().current());
        assertEquals(PAID, pools.tryPay(new Cost(5, 10)));
        pools.health().drain(12);
        for (int i = 0; i < 60; i++) pools.step(true);
        assertEquals(90, pools.stamina().current());
        for (int i = 0; i < 29; i++) pools.step(false);
        assertEquals(25, pools.focus().current());
        assertEquals(94, pools.stamina().current());
        pools.step(false);
        assertEquals(26, pools.focus().current());
        assertEquals(95, pools.stamina().current());
        assertEquals(38, pools.health().current());
    }
}

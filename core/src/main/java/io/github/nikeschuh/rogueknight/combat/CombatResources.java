package io.github.nikeschuh.rogueknight.combat;

import java.util.Objects;

/** Resource state for a run. Action costs are validated together before any resource is spent. */
public final class CombatResources {
    public static final int BASE_STAMINA = 100;
    private static final int STAMINA_INTERVAL = 6;
    private static final int FOCUS_INTERVAL = 30;

    public enum Payment { PAID, NOT_ENOUGH_FOCUS, NOT_ENOUGH_STAMINA, NO_HEALTH }

    public record Cost(int focus, int stamina) {
        public Cost {
            if (focus < 0 || stamina < 0) throw new IllegalArgumentException("Action costs must be nonnegative");
        }
    }

    private final ResourcePool health;
    private final ResourcePool focus;
    private final ResourcePool stamina;
    private int recoveryTicks;

    public CombatResources(DerivedCombatStats stats) {
        health = new ResourcePool(stats.maxHealth());
        focus = new ResourcePool(stats.focusCapacity());
        stamina = new ResourcePool(BASE_STAMINA);
    }

    public ResourcePool health() { return health; }
    public ResourcePool focus() { return focus; }
    public ResourcePool stamina() { return stamina; }

    public void restoreAtShrine() {
        health.recover(health.capacity());
        focus.recover(focus.capacity());
        stamina.recover(stamina.capacity());
        recoveryTicks = 0;
    }

    public void syncCapacity(DerivedCombatStats stats) {
        health.resize(stats.maxHealth());
        focus.resize(stats.focusCapacity());
    }

    public Payment quote(Cost cost) {
        Objects.requireNonNull(cost, "action cost");
        if (health.current() == 0) return Payment.NO_HEALTH;
        if (focus.current() < cost.focus()) return Payment.NOT_ENOUGH_FOCUS;
        if (stamina.current() < cost.stamina()) return Payment.NOT_ENOUGH_STAMINA;
        return Payment.PAID;
    }

    public Payment tryPay(Cost cost) {
        var payment = quote(cost);
        if (payment != Payment.PAID) return payment;
        focus.trySpend(cost.focus());
        stamina.trySpend(cost.stamina());
        recoveryTicks = 0;
        return Payment.PAID;
    }

    /** Recovery uses fixed ticks, not rendering time. Health has no passive recovery. */
    public void step(boolean acting) {
        if (acting || health.current() == 0) {
            recoveryTicks = 0;
            return;
        }
        recoveryTicks++;
        if (recoveryTicks % STAMINA_INTERVAL == 0) stamina.recover(1);
        if (recoveryTicks == FOCUS_INTERVAL) {
            focus.recover(1);
            recoveryTicks = 0;
        }
    }
}

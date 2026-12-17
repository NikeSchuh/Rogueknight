package io.github.nikeschuh.rogueknight.combat;

import java.util.Objects;

/** Run-owned healing consumable; only a successful drink spends a charge. */
public final class HealingFlask {
    public enum Status { HEALED, FULL_HEALTH, EMPTY, DOWN, COOLDOWN }
    public record Drink(Status status, int recovered) {}

    private final int capacity;
    private final int healAmount;
    private static final int COOLDOWN_TICKS = 12;
    private int cooldown;
    private int charges;

    public static HealingFlask starter() { return new HealingFlask(3, 25); }

    public HealingFlask(int capacity, int healAmount) {
        if (capacity <= 0 || healAmount <= 0) throw new IllegalArgumentException("Flask values must be positive");
        this.capacity = this.charges = capacity;
        this.healAmount = healAmount;
    }

    public void restoreCharges(int saved) {
        if (saved < 0) throw new IllegalArgumentException("Invalid flask charges");
        charges = Math.min(saved, capacity);
        cooldown = 0;
    }

    public int charges() { return charges; }
    public int capacity() { return capacity; }

    /** HEALED means a drink would succeed. This method never mutates the pool. */
    public Status status(ResourcePool health) {
        Objects.requireNonNull(health, "health");
        if (health.current() == 0) return Status.DOWN;
        if (cooldown > 0) return Status.COOLDOWN;
        if (health.current() == health.capacity()) return Status.FULL_HEALTH;
        if (charges == 0) return Status.EMPTY;
        return Status.HEALED;
    }

    public float cooldownFraction() { return cooldown / (float) COOLDOWN_TICKS; }

    public void step() {
        if (cooldown > 0) cooldown--;
    }

    public Drink drink(ResourcePool health) {
        var availability = status(health);
        if (availability != Status.HEALED) return new Drink(availability, 0);
        int healed = health.recover(healAmount);
        charges--;
        cooldown = COOLDOWN_TICKS;
        return new Drink(Status.HEALED, healed);
    }

    /** Returns the number of charges restored. */
    public int refill() {
        int added = capacity - charges;
        charges = capacity;
        return added;
    }
}

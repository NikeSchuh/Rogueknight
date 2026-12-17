package io.github.nikeschuh.rogueknight.combat;

/** Whole points in [0, capacity]. No locks: the simulation owns mutations. */
public final class ResourcePool {
    private int capacity;
    private int current;

    public ResourcePool(int capacity) {
        requireNonnegative(capacity);
        this.capacity = this.current = capacity;
    }

    public int current() { return current; }
    public int capacity() { return capacity; }

    /** Preserve current points when increasing capacity; clamp when it shrinks. */
    public void resize(int capacity) {
        requireNonnegative(capacity);
        this.capacity = capacity;
        current = Math.min(current, capacity);
    }

    /** All-or-nothing payment; an unaffordable cost leaves this pool unchanged. */
    public boolean trySpend(int amount) {
        requireNonnegative(amount);
        if (amount > current) return false;
        current -= amount;
        return true;
    }

    /** Damage or external drains can consume whatever remains. Returns the amount lost. */
    public int drain(int amount) {
        requireNonnegative(amount);
        int lost = Math.min(amount, current);
        current -= lost;
        return lost;
    }

    /** Returns the amount recovered, preventing overflow and overfill. */
    public int recover(int amount) {
        requireNonnegative(amount);
        int recovered = Math.min(amount, capacity - current);
        current += recovered;
        return recovered;
    }

    private static void requireNonnegative(int value) {
        if (value < 0) throw new IllegalArgumentException("Resource amounts must be nonnegative");
    }
}

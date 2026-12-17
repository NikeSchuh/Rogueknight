package io.github.nikeschuh.rogueknight.screen;

/**
 * Fixed-capacity FIFO of reusable visual effect slots. Overload replaces the oldest
 * entry in this lane; authoritative combat warnings must never enter a cosmetic lane.
 */
final class TransientEffectPool {
    static final class Slot {
        long key;
        double x;
        double y;
        long tick;
        int amount;
    }

    private final Slot[] slots;
    private int size;

    TransientEffectPool(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("Positive effect capacity required");
        slots = new Slot[capacity];
        for (int i = 0; i < capacity; i++) slots[i] = new Slot();
    }

    int size() { return size; }
    Slot at(int index) { return slots[index]; }

    Slot find(long key) {
        int index = indexOf(key);
        return index == -1 ? null : slots[index];
    }

    /** Unkeyed position, used for individual footfalls and casts. */
    void add(double x, double y, long tick) { add(0, x, y, tick, 0); }

    /**
     * Keyed damage feedback keeps one slot per target. Refresh its FIFO position
     * and coalesce nearby hits just as the original damage labels did.
     */
    void addHit(long key, double x, double y, long tick, int amount) {
        int index = indexOf(key);
        if (index >= 0) {
            var previous = slots[index];
            if (tick >= previous.tick && tick - previous.tick <= 7) {
                amount = (int) Math.min(Integer.MAX_VALUE, (long) amount + previous.amount);
            }
            remove(index);
        }
        add(key, x, y, tick, amount);
    }

    void expire(long tick, long lifetime) {
        for (int i = size - 1; i >= 0; i--) {
            if (tick - slots[i].tick >= lifetime) remove(i);
        }
    }

    void clear() { size = 0; }

    private int indexOf(long key) {
        for (int i = 0; i < size; i++) if (slots[i].key == key) return i;
        return -1;
    }

    private void add(long key, double x, double y, long tick, int amount) {
        if (size == slots.length) remove(0);
        var slot = slots[size++];
        slot.key = key;
        slot.x = x;
        slot.y = y;
        slot.tick = tick;
        slot.amount = amount;
    }

    private void remove(int index) {
        var reusable = slots[index];
        System.arraycopy(slots, index + 1, slots, index, --size - index);
        slots[size] = reusable;
    }
}

package io.github.nikeschuh.rogueknight.simulation;

import java.util.List;
import java.util.Objects;

/** Selects a weighted drop with exactly one draw from the run's loot stream. */
public final class LootTable<T> {
    public record Entry<T>(T drop, int weight) {
        public Entry {
            Objects.requireNonNull(drop, "drop");
            if (weight <= 0) throw new IllegalArgumentException("Loot weight must be positive");
        }
    }

    private final List<Entry<T>> entries;
    private final int totalWeight;

    public LootTable(List<Entry<T>> entries) {
        this.entries = List.copyOf(entries);
        if (this.entries.isEmpty()) throw new IllegalArgumentException("Loot table cannot be empty");
        int total = 0;
        for (var entry : this.entries) total = Math.addExact(total, entry.weight());
        totalWeight = total;
    }

    public T roll(RunRandom random) {
        int roll = random.nextLootIndex(totalWeight);
        for (var entry : entries) {
            if (roll < entry.weight()) return entry.drop();
            roll -= entry.weight();
        }
        throw new IllegalStateException("Loot roll fell outside its table");
    }
}

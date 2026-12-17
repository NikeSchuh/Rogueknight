package io.github.nikeschuh.rogueknight.equipment.inventory;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Run-owned bag and room-local drops. A transfer changes ownership only after every check succeeds. */
public final class Inventory {
    public static final int CAPACITY = 8;
    public static final int MAX_GROUND_ITEMS = 256;

    public enum Pickup { STORED, FULL, NOT_FOUND }

    public record Placement(ContentId room, double x, double y) {
        public Placement {
            Objects.requireNonNull(room, "item room");
            if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || y < 0) {
                throw new IllegalArgumentException("Invalid ground item position");
            }
        }
    }

    public record GroundItem(ItemInstance item, Placement placement) {
        public GroundItem {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(placement, "placement");
        }
    }

    /** Empty slots are absent; preserving indices preserves the player's bag layout. */
    public record Snapshot(Map<Integer, ItemInstance> slots, List<GroundItem> ground) {
        public static final Snapshot EMPTY = new Snapshot(Map.of(), List.of());

        public Snapshot {
            slots = Map.copyOf(slots);
            ground = ground.stream().sorted(java.util.Comparator.comparing(drop -> drop.item().instanceId())).toList();
            if (ground.size() > MAX_GROUND_ITEMS) throw new IllegalArgumentException("Too many ground items");
            var unique = new HashSet<UUID>();
            for (var entry : slots.entrySet()) {
                checkSlot(entry.getKey());
                if (!unique.add(entry.getValue().instanceId())) throw new IllegalArgumentException("Duplicate inventory item ID");
            }
            for (var drop : ground) {
                if (!unique.add(drop.item().instanceId())) throw new IllegalArgumentException("Duplicate ground item ID");
            }
        }
    }

    private final ItemInstance[] bag = new ItemInstance[CAPACITY];
    private final Map<UUID, GroundItem> ground = new LinkedHashMap<>();
    private final Runnable changed;

    public Inventory(Snapshot initial, Runnable changed) {
        this.changed = Objects.requireNonNull(changed);
        initial.slots().forEach((slot, item) -> bag[slot] = item);
        for (var drop : initial.ground()) ground.put(drop.item().instanceId(), drop);
    }

    public Optional<ItemInstance> at(int slot) {
        checkSlot(slot);
        return Optional.ofNullable(bag[slot]);
    }

    public int occupied() {
        int count = 0;
        for (var item : bag) if (item != null) count++;
        return count;
    }

    public List<GroundItem> groundIn(ContentId room) {
        return ground.values().stream().filter(drop -> drop.placement().room().equals(room)).toList();
    }

    /** Adds authored or generated loot without allowing the same UUID to exist twice. */
    public boolean place(GroundItem drop) {
        Objects.requireNonNull(drop);
        if (ground.size() >= MAX_GROUND_ITEMS || contains(drop.item().instanceId())) return false;
        ground.put(drop.item().instanceId(), drop);
        changed.run();
        return true;
    }

    public Pickup pickup(ContentId room, UUID id) {
        var drop = ground.get(id);
        if (drop == null || !drop.placement().room().equals(room)) return Pickup.NOT_FOUND;
        for (int i = 0; i < CAPACITY; i++) {
            if (bag[i] == null) {
                bag[i] = drop.item();
                ground.remove(id);
                changed.run();
                return Pickup.STORED;
            }
        }
        return Pickup.FULL;
    }

    /** Move to an empty destination or swap with its occupant. */
    public boolean moveOrSwap(int from, int to) {
        checkSlot(from);
        checkSlot(to);
        if (from == to || bag[from] == null) return false;
        var item = bag[from];
        bag[from] = bag[to];
        bag[to] = item;
        changed.run();
        return true;
    }

    public boolean drop(int slot, Placement placement) {
        checkSlot(slot);
        Objects.requireNonNull(placement);
        if (bag[slot] == null || ground.size() >= MAX_GROUND_ITEMS) return false;
        var item = bag[slot];
        ground.put(item.instanceId(), new GroundItem(item, placement));
        bag[slot] = null;
        changed.run();
        return true;
    }

    private boolean contains(UUID id) {
        if (ground.containsKey(id)) return true;
        for (var item : bag) if (item != null && item.instanceId().equals(id)) return true;
        return false;
    }

    public Snapshot snapshot() {
        var slots = new LinkedHashMap<Integer, ItemInstance>();
        for (int i = 0; i < CAPACITY; i++) if (bag[i] != null) slots.put(i, bag[i]);
        return new Snapshot(slots, new ArrayList<>(ground.values()));
    }

    private static void checkSlot(int slot) {
        if (slot < 0 || slot >= CAPACITY) throw new IllegalArgumentException("Invalid inventory slot " + slot);
    }
}

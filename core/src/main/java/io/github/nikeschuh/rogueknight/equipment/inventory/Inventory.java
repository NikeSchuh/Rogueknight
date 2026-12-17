package io.github.nikeschuh.rogueknight.equipment.inventory;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentSlot;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentLoadout;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentLoadout.Baseline;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Run-owned bag, equipment, and room-local drops. A transfer changes ownership only after every check succeeds. */
public final class Inventory {
    public static final int CAPACITY = 8;
    public static final int MAX_GROUND_ITEMS = 256;

    public enum Pickup { STORED, FULL, NOT_FOUND }
    public enum Transfer { MOVED, EMPTY, INVALID_CATEGORY, REQUIREMENTS, DEPENDENT_REQUIREMENTS, FULL }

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
    public record Snapshot(Map<Integer, ItemInstance> slots, List<GroundItem> ground,
                           Map<EquipmentSlot, ItemInstance> equipped) {
        public static final Snapshot EMPTY = new Snapshot(Map.of(), List.of());

        public Snapshot(Map<Integer, ItemInstance> slots, List<GroundItem> ground) {
            this(slots, ground, Map.of());
        }

        public Snapshot {
            slots = Map.copyOf(slots);
            equipped = Map.copyOf(equipped);
            ground = ground.stream().sorted(java.util.Comparator.comparing(drop -> drop.item().instanceId())).toList();
            if (ground.size() > MAX_GROUND_ITEMS) throw new IllegalArgumentException("Too many ground items");
            var unique = new HashSet<UUID>();
            for (var entry : slots.entrySet()) {
                checkSlot(entry.getKey());
                if (!unique.add(entry.getValue().instanceId())) throw new IllegalArgumentException("Duplicate inventory item ID");
            }
            for (var entry : equipped.entrySet()) {
                var item = entry.getValue();
                if (!entry.getKey().accepts(item.properties().slot())) {
                    throw new IllegalArgumentException("Invalid item category for " + entry.getKey().id());
                }
                if (!unique.add(item.instanceId())) throw new IllegalArgumentException("Duplicate equipped item ID");
            }
            for (var drop : ground) {
                if (!unique.add(drop.item().instanceId())) throw new IllegalArgumentException("Duplicate ground item ID");
            }
        }
    }

    private final ItemInstance[] bag = new ItemInstance[CAPACITY];
    private final EnumMap<EquipmentSlot, ItemInstance> equipped = new EnumMap<>(EquipmentSlot.class);
    private final Map<UUID, GroundItem> ground = new LinkedHashMap<>();
    private final Runnable changed;

    public Inventory(Snapshot initial, Runnable changed) {
        this.changed = Objects.requireNonNull(changed);
        initial.slots().forEach((slot, item) -> bag[slot] = item);
        equipped.putAll(initial.equipped());
        for (var drop : initial.ground()) ground.put(drop.item().instanceId(), drop);
    }

    public Optional<ItemInstance> at(int slot) {
        checkSlot(slot);
        return Optional.ofNullable(bag[slot]);
    }

    public Optional<ItemInstance> equippedAt(EquipmentSlot slot) {
        return Optional.ofNullable(equipped.get(Objects.requireNonNull(slot)));
    }

    /** Equipping into an occupied position swaps its old item into the original bag index. */
    public Transfer equip(int from, EquipmentSlot slot, Values intrinsic) {
        return equip(from, slot, new Baseline(intrinsic));
    }

    public Transfer equip(int from, EquipmentSlot slot, Baseline intrinsic) {
        checkSlot(from);
        Objects.requireNonNull(slot, "equipment slot");
        Objects.requireNonNull(intrinsic, "intrinsic attributes");
        var item = bag[from];
        if (item == null) return Transfer.EMPTY;
        if (!slot.accepts(item.properties().slot())) return Transfer.INVALID_CATEGORY;

        var projected = new EnumMap<>(equipped);
        var displaced = projected.put(slot, item);
        var supported = EquipmentLoadout.supported(projected, intrinsic);
        if (!supported.contains(slot)) return Transfer.REQUIREMENTS;
        if (losesSupport(slot, intrinsic, supported)) return Transfer.DEPENDENT_REQUIREMENTS;

        equipped.put(slot, item);
        bag[from] = displaced;
        changed.run();
        return Transfer.MOVED;
    }

    /** Removing gear never drops it or other dependent gear implicitly. */
    public Transfer unequip(EquipmentSlot slot, Values intrinsic) {
        return unequip(slot, new Baseline(intrinsic));
    }

    public Transfer unequip(EquipmentSlot slot, Baseline intrinsic) {
        Objects.requireNonNull(intrinsic, "intrinsic attributes");
        var item = equipped.get(Objects.requireNonNull(slot, "equipment slot"));
        if (item == null) return Transfer.EMPTY;
        int target = 0;
        while (target < CAPACITY && bag[target] != null) target++;
        if (target == CAPACITY) return Transfer.FULL;

        var projected = new EnumMap<>(equipped);
        projected.remove(slot);
        if (losesSupport(slot, intrinsic, EquipmentLoadout.supported(projected, intrinsic))) {
            return Transfer.DEPENDENT_REQUIREMENTS;
        }

        equipped.remove(slot);
        bag[target] = item;
        changed.run();
        return Transfer.MOVED;
    }

    private boolean losesSupport(EquipmentSlot changing, Baseline intrinsic, java.util.Set<EquipmentSlot> projected) {
        return EquipmentLoadout.supported(equipped, intrinsic).stream()
            .anyMatch(slot -> slot != changing && !projected.contains(slot));
    }

    public void syncEquipmentBonuses(CombatAttributes attributes) {
        EquipmentLoadout.apply(attributes, equipped);
    }

    /** Known gameplay dialogue conditions consume template IDs, not unique instance IDs. */
    public Map<ContentId, ContentId> equippedTemplates() {
        var templates = new LinkedHashMap<ContentId, ContentId>();
        equipped.forEach((slot, item) -> templates.put(slot.id(), item.templateId()));
        return Map.copyOf(templates);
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
        for (var item : equipped.values()) if (item.instanceId().equals(id)) return true;
        return false;
    }

    public Snapshot snapshot() {
        var slots = new LinkedHashMap<Integer, ItemInstance>();
        for (int i = 0; i < CAPACITY; i++) if (bag[i] != null) slots.put(i, bag[i]);
        return new Snapshot(slots, new ArrayList<>(ground.values()), equipped);
    }

    private static void checkSlot(int slot) {
        if (slot < 0 || slot >= CAPACITY) throw new IllegalArgumentException("Invalid inventory slot " + slot);
    }
}

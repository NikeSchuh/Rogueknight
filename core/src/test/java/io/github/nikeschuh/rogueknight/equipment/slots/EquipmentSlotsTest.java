package io.github.nikeschuh.rogueknight.equipment.slots;

import com.badlogic.gdx.Input.Keys;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Rarity;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Slot;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory.GroundItem;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory.Placement;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory.Snapshot;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory.Transfer;
import io.github.nikeschuh.rogueknight.equipment.inventory.InventoryPanel;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class EquipmentSlotsTest {
    private static final Values STATS = new Values(10, 10, 10, 10);
    private static final ContentId ROOM = new ContentId("rogueknight:room/ashwick-courtyard");
    private static final Placement FEET = new Placement(ROOM, 216, 203);

    @Test void allNamedSlotsHaveDistinctStableIdsAndExplicitCategories() {
        var slots = List.of(EquipmentSlot.values());
        assertEquals(List.of("Helmet", "Chest", "Boots", "Leggings", "Weapon", "Ring 1", "Ring 2"),
            slots.stream().map(EquipmentSlot::label).toList());
        assertEquals(7, slots.stream().map(EquipmentSlot::id).distinct().count());
        assertEquals(List.of(Slot.HEAD, Slot.CHEST, Slot.FEET, Slot.LEGS, Slot.MAIN_HAND, Slot.RING, Slot.RING),
            slots.stream().map(EquipmentSlot::category).toList());
        assertEquals(new ContentId("rogueknight:slot/ring-1"), EquipmentSlot.RING_1.id());
        assertEquals(new ContentId("rogueknight:slot/ring-2"), EquipmentSlot.RING_2.id());
        for (var position : slots) {
            assertSame(position, EquipmentSlot.fromId(position.id()));
            for (var category : Slot.values()) {
                assertEquals(category == position.category(), position.accepts(category));
            }
        }
        assertThrows(IllegalArgumentException.class,
            () -> EquipmentSlot.fromId(new ContentId("rogueknight:slot/not-valid")));
    }

    @Test void requirementsAndWrongCategoryRejectWithoutTouchingBagGearOrAutosave() {
        var sword = item(1, Slot.MAIN_HAND);
        var helm = item(2, Slot.HEAD, Map.of(Attribute.VITALITY, 11));
        var existing = item(3, Slot.HEAD);
        var initial = new Snapshot(Map.of(0, sword, 1, helm), List.of(), Map.of(EquipmentSlot.HELMET, existing));
        var saves = new AtomicInteger();
        var inventory = new Inventory(initial, saves::incrementAndGet);
        assertEquals(Transfer.INVALID_CATEGORY, inventory.equip(0, EquipmentSlot.HELMET, STATS));
        assertEquals(Transfer.REQUIREMENTS, inventory.equip(1, EquipmentSlot.HELMET, STATS));
        assertEquals(Transfer.EMPTY, inventory.equip(2, EquipmentSlot.HELMET, STATS));
        assertEquals(initial, inventory.snapshot());
        assertEquals(0, saves.get());
        assertEquals(Transfer.MOVED, inventory.equip(1, EquipmentSlot.HELMET, new Values(11, 10, 10, 10)));
        assertSame(helm, inventory.equippedAt(EquipmentSlot.HELMET).orElseThrow());
        assertSame(existing, inventory.at(1).orElseThrow());
        assertEquals(1, saves.get(), "An atomic swap queues one autosave");
    }

    @Test void separateRingsMayShareTemplateButAnInstanceNeverHasTwoOwners() {
        var ring1 = item(1, Slot.RING);
        var ring2 = item(2, Slot.RING);
        assertEquals(ring1.templateId(), ring2.templateId());
        var inventory = new Inventory(new Snapshot(Map.of(0, ring1, 1, ring2), List.of()), () -> {});
        assertEquals(Transfer.MOVED, inventory.equip(0, EquipmentSlot.RING_1, STATS));
        assertEquals(Transfer.EMPTY, inventory.equip(0, EquipmentSlot.RING_2, STATS));
        assertFalse(inventory.place(new GroundItem(ring1, FEET)));
        assertEquals(Transfer.MOVED, inventory.equip(1, EquipmentSlot.RING_2, STATS));
        assertEquals(2, inventory.snapshot().equipped().size());
        assertThrows(IllegalArgumentException.class, () -> new Snapshot(Map.of(), List.of(),
            Map.of(EquipmentSlot.RING_1, ring1, EquipmentSlot.RING_2, ring1)));
        assertThrows(IllegalArgumentException.class, () -> new Snapshot(Map.of(0, ring1), List.of(),
            Map.of(EquipmentSlot.RING_1, ring1)));
        assertThrows(IllegalArgumentException.class, () -> new Snapshot(Map.of(), List.of(new GroundItem(ring1, FEET)),
            Map.of(EquipmentSlot.RING_1, ring1)));
        assertThrows(IllegalArgumentException.class, () -> new Snapshot(Map.of(), List.of(),
            Map.of(EquipmentSlot.WEAPON, ring1)));
    }

    @Test void fullBagCannotLoseGearButOccupiedEquipmentIsStillSwappable() {
        var bag = new LinkedHashMap<Integer, ItemInstance>();
        for (int i = 0; i < Inventory.CAPACITY; i++) bag.put(i, item(10 + i, Slot.RING));
        var ring = item(1, Slot.RING);
        var initial = new Snapshot(bag, List.of(), Map.of(EquipmentSlot.RING_1, ring));
        var saves = new AtomicInteger();
        var inventory = new Inventory(initial, saves::incrementAndGet);
        assertEquals(Transfer.FULL, inventory.unequip(EquipmentSlot.RING_1, STATS));
        assertEquals(initial, inventory.snapshot());
        assertEquals(0, saves.get());
        var replacement = bag.get(7);
        assertEquals(Transfer.MOVED, inventory.equip(7, EquipmentSlot.RING_1, STATS));
        assertSame(replacement, inventory.equippedAt(EquipmentSlot.RING_1).orElseThrow());
        assertSame(ring, inventory.at(7).orElseThrow());
        assertTrue(inventory.drop(4, FEET));
        assertEquals(Transfer.MOVED, inventory.unequip(EquipmentSlot.RING_1, STATS));
        assertSame(replacement, inventory.at(4).orElseThrow());
        assertTrue(inventory.equippedAt(EquipmentSlot.RING_1).isEmpty());
        assertEquals(3, saves.get());
    }

    @Test void currentSavePreservesInstancesAndLegacyTemplateIdsAndMigratesOldV3() {
        var base = SaveSlots.newRun(12, ROOM, 128, 128);
        var ring = item(321, Slot.RING);
        var sword = item(322, Slot.MAIN_HAND);
        var inventory = new Snapshot(Map.of(6, item(323, Slot.LEGS)), List.of(new GroundItem(item(324, Slot.HEAD), FEET)),
            Map.of(EquipmentSlot.RING_2, ring, EquipmentSlot.WEAPON, sword));
        var run = new RunProgress(withInventory(base, inventory));
        assertEquals(sword.templateId(), run.equipment().get(EquipmentSlot.WEAPON.id()));
        assertEquals(ring.templateId(), run.equipment().get(EquipmentSlot.RING_2.id()));
        var decoded = SaveCodec.decode(SaveCodec.encode(run.snapshot(base.player(), 30)));
        assertEquals(inventory, decoded.inventory());
        assertEquals(base.equipment(), decoded.equipment(), "Legacy IDs must survive alongside the item instances");
        assertThrows(IllegalArgumentException.class, () -> SaveCodec.decode(SaveCodec.encode(decoded).replace(
            "\"rogueknight:slot/ring-2\"", "\"rogueknight:slot/not-valid\"")));
        var old = withInventory(base, new Snapshot(inventory.slots(), inventory.ground()));
        var migrated = SaveCodec.decodeWithVersion(SaveCodec.encode(old).replace("\"version\":" + SaveSnapshot.CURRENT_VERSION, "\"version\":3"));
        assertEquals(3, migrated.originalVersion());
        assertEquals(SaveSnapshot.CURRENT_VERSION, migrated.snapshot().version());
        assertEquals(old.inventory(), migrated.snapshot().inventory());
        assertEquals(base.equipment(), migrated.snapshot().equipment());
    }

    @Test void menuTransfersToBothRingsAndDoesNotLeakInputIntoGameplay() {
        var ring1 = item(7, Slot.RING);
        var ring2 = item(8, Slot.RING);
        var inventory = new Inventory(new Snapshot(Map.of(0, ring1, 1, ring2), List.of()), () -> {});
        var panel = new InventoryPanel();
        var input = new ActionInput();
        input.focus(ActionInput.Focus.INVENTORY);
        press(input, panel, inventory, Keys.ENTER);
        press(input, panel, inventory, Keys.TAB);
        assertEquals(InventoryPanel.Result.BLOCKED, press(input, panel, inventory, Keys.ENTER)); // Helmet
        press(input, panel, inventory, Keys.LEFT);
        press(input, panel, inventory, Keys.LEFT);
        assertEquals(InventoryPanel.Result.CHANGED, press(input, panel, inventory, Keys.ENTER)); // Ring 1
        press(input, panel, inventory, Keys.TAB);
        press(input, panel, inventory, Keys.RIGHT);
        press(input, panel, inventory, Keys.ENTER);
        press(input, panel, inventory, Keys.TAB);
        press(input, panel, inventory, Keys.RIGHT);
        assertEquals(InventoryPanel.Result.CHANGED, press(input, panel, inventory, Keys.ENTER)); // Ring 2
        assertSame(ring1, inventory.equippedAt(EquipmentSlot.RING_1).orElseThrow());
        assertSame(ring2, inventory.equippedAt(EquipmentSlot.RING_2).orElseThrow());
        assertFalse(input.takePress(ActionInput.Action.ATTACK));
        assertEquals(0, input.walkX());
        assertEquals(InventoryPanel.Result.CHANGED, press(input, panel, inventory, Keys.ENTER)); // take off
        assertSame(ring2, inventory.at(0).orElseThrow());
    }

    private static InventoryPanel.Result press(ActionInput input, InventoryPanel panel, Inventory inventory, int key) {
        input.keyDown(key);
        input.keyUp(key);
        return panel.update(input, 1280, 720, inventory, FEET, new EquipmentLoadout.Baseline(STATS));
    }

    private static SaveSnapshot withInventory(SaveSnapshot base, Snapshot inventory) {
        return new SaveSnapshot(base.version(), base.seed(), base.shrine(), base.player(), base.equipment(),
            base.worldFlags(), base.discoveredFacts(), base.exploration(), base.playTicks(), base.savedAt(), base.journal(),
            base.loadout(), inventory);
    }

    private static ItemInstance item(long id, Slot slot) { return item(id, slot, Map.of()); }
    private static ItemInstance item(long id, Slot slot, Map<Attribute, Integer> requirements) {
        return new ItemInstance(new UUID(0, id), new ContentId("rogueknight:item/test"),
            new ItemProperties("Fixture " + slot.name(), Rarity.COMMON, 1, slot, requirements, Optional.empty()));
    }
}

package io.github.nikeschuh.rogueknight.equipment.slots;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Rarity;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Slot;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory.Snapshot;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory.Transfer;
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
import java.util.concurrent.atomic.AtomicReference;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.ROWAN_BASE;
import static org.junit.jupiter.api.Assertions.*;

final class EquipmentTransactionsTest {
    private static final ContentId ROOM = new ContentId("rogueknight:room/ashwick-courtyard");
    private static final Attribute AGILITY = Attribute.AGILITY;
    private static final Attribute VITALITY = Attribute.VITALITY;
    private static final Attribute FAITH = Attribute.FAITH;

    @Test void swapWithFullBagPublishesOneCompleteSnapshotAndKeepsDependentWeapon() {
        var oldRing = item(1, Slot.RING, Map.of(), Map.of(AGILITY, 4));
        var blade = item(2, Slot.MAIN_HAND, Map.of(AGILITY, 14), Map.of());
        var weak = item(3, Slot.RING, Map.of(), Map.of(AGILITY, 3));
        var strong = item(4, Slot.RING, Map.of(), Map.of(AGILITY, 5));
        var bag = new LinkedHashMap<Integer, ItemInstance>();
        bag.put(0, weak);
        bag.put(1, strong);
        for (int i = 2; i < Inventory.CAPACITY; i++) bag.put(i, item(20 + i, Slot.HEAD, Map.of(), Map.of()));
        var start = new Snapshot(bag, List.of(), Map.of(EquipmentSlot.RING_1, oldRing, EquipmentSlot.WEAPON, blade));
        var ref = new AtomicReference<Inventory>();
        var callbacks = new java.util.ArrayList<Snapshot>();
        var inv = new Inventory(start, () -> callbacks.add(ref.get().snapshot()));
        ref.set(inv);

        assertEquals(Transfer.DEPENDENT_REQUIREMENTS, inv.equip(0, EquipmentSlot.RING_1, ROWAN_BASE));
        assertEquals(start, inv.snapshot());
        assertTrue(callbacks.isEmpty());
        assertEquals(Transfer.MOVED, inv.equip(1, EquipmentSlot.RING_1, ROWAN_BASE));
        assertSame(oldRing, inv.at(1).orElseThrow());
        assertSame(strong, inv.equippedAt(EquipmentSlot.RING_1).orElseThrow());
        assertSame(blade, inv.equippedAt(EquipmentSlot.WEAPON).orElseThrow());
        assertEquals(Inventory.CAPACITY, inv.occupied());
        assertEquals(List.of(inv.snapshot()), callbacks);
    }

    @Test void removingSupportingRingRejectsAtomicallyUntilDependentGearIsRemoved() {
        var oldRing = item(1, Slot.RING, Map.of(), Map.of(AGILITY, 4));
        var blade = item(2, Slot.MAIN_HAND, Map.of(AGILITY, 14), Map.of(VITALITY, 2));
        var state = new Snapshot(Map.of(), List.of(), Map.of(EquipmentSlot.RING_1, oldRing, EquipmentSlot.WEAPON, blade));
        var writes = new AtomicInteger();
        var inv = new Inventory(state, writes::incrementAndGet);
        var attributes = CombatAttributes.forRowan();
        inv.syncEquipmentBonuses(attributes);
        assertEquals(14, attributes.value(AGILITY));
        assertEquals(12, attributes.value(VITALITY));
        assertEquals(Transfer.DEPENDENT_REQUIREMENTS,
            inv.unequip(EquipmentSlot.RING_1, EquipmentLoadout.intrinsic(attributes)));
        assertEquals(state, inv.snapshot());
        assertEquals(0, writes.get());

        assertEquals(Transfer.MOVED, inv.unequip(EquipmentSlot.WEAPON, EquipmentLoadout.intrinsic(attributes)));
        assertEquals(Transfer.MOVED, inv.unequip(EquipmentSlot.RING_1, EquipmentLoadout.intrinsic(attributes)));
        inv.syncEquipmentBonuses(attributes);
        assertEquals(ROWAN_BASE, attributes.effective());
        assertSame(blade, inv.at(0).orElseThrow());
        assertSame(oldRing, inv.at(1).orElseThrow());
        assertTrue(inv.snapshot().equipped().isEmpty());
        assertEquals(2, writes.get());
    }

    @Test void candidateCannotSelfQualifyOrBootstrapFromGearItWouldInvalidate() {
        var ring = item(1, Slot.RING, Map.of(), Map.of(AGILITY, 4));
        var cap = item(2, Slot.HEAD, Map.of(AGILITY, 14), Map.of(FAITH, 6));
        var circular = item(3, Slot.RING, Map.of(FAITH, 16), Map.of(AGILITY, 4));
        var self = item(4, Slot.RING, Map.of(AGILITY, 15), Map.of(AGILITY, 10));
        var inv = new Inventory(new Snapshot(Map.of(0, circular, 1, self), List.of(),
            Map.of(EquipmentSlot.RING_1, ring, EquipmentSlot.HELMET, cap)),
            () -> fail("An unsupported item must not mutate inventory"));
        var before = inv.snapshot();
        assertEquals(Transfer.REQUIREMENTS, inv.equip(0, EquipmentSlot.RING_1, ROWAN_BASE));
        assertEquals(Transfer.REQUIREMENTS, inv.equip(1, EquipmentSlot.RING_2, ROWAN_BASE));
        assertEquals(before, inv.snapshot());
    }

    @Test void externalPenaltyIsNotClampedBeforeEquipmentIsProjected() {
        var ring = item(1, Slot.RING, Map.of(), Map.of(AGILITY, 10));
        var blade = item(2, Slot.MAIN_HAND, Map.of(AGILITY, 6), Map.of());
        var inv = new Inventory(new Snapshot(Map.of(0, blade), List.of(), Map.of(EquipmentSlot.RING_1, ring)),
            () -> fail("Projected stat should be five, not ten"));
        var attributes = CombatAttributes.forRowan();
        attributes.put(new Source(SourceKind.PASSIVE, new ContentId("rogueknight:passive/test-curse")), Map.of(AGILITY, -15));
        inv.syncEquipmentBonuses(attributes);
        assertEquals(5, attributes.value(AGILITY));
        assertEquals(Transfer.REQUIREMENTS, inv.equip(0, EquipmentSlot.WEAPON, EquipmentLoadout.intrinsic(attributes)));
    }

    @Test void saveReloadRetainsExactRolledBonusesAndOlderInstancesStillRead() {
        var start = SaveSlots.newRun(12, ROOM, 128, 128);
        var run = new RunProgress(start);
        var ring = item(1, Slot.RING, Map.of(), Map.of(FAITH, 4));
        var inv = run.inventory();
        assertTrue(inv.place(new Inventory.GroundItem(ring, new Inventory.Placement(ROOM, 128, 128))));
        assertEquals(Inventory.Pickup.STORED, inv.pickup(ROOM, ring.instanceId()));
        assertEquals(Transfer.MOVED, inv.equip(0, EquipmentSlot.RING_1, ROWAN_BASE));
        String serialized = SaveCodec.encode(run.snapshot(start.player(), 30));
        var saved = SaveCodec.decode(serialized);
        assertEquals(inv.snapshot(), saved.inventory());
        var restored = new Inventory(saved.inventory(), () -> {});
        var attributes = CombatAttributes.forRowan();
        restored.syncEquipmentBonuses(attributes);
        assertEquals(14, attributes.value(FAITH));

        String old = SaveCodec.encode(start).replace("\"version\":" + SaveSnapshot.CURRENT_VERSION, "\"version\":4");
        var migrated = SaveCodec.decodeWithVersion(old);
        assertEquals(4, migrated.originalVersion());
        assertEquals(start, migrated.snapshot());
    }

    private static ItemInstance item(long id, Slot slot, Map<Attribute, Integer> requirements, Map<Attribute, Integer> bonuses) {
        return new ItemInstance(new UUID(0, id), new ContentId("rogueknight:item/equipment-fixture"),
            new ItemProperties("Fixture " + slot.name(), Rarity.COMMON, 1, slot, requirements, Optional.empty(), bonuses));
    }
}

package io.github.nikeschuh.rogueknight.equipment.slots;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.*;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.ROWAN_BASE;
import static org.junit.jupiter.api.Assertions.*;

final class GearStatsTest {
    private static final ContentId COTTAGE = new ContentId("rogueknight:room/cottage");
    private static final ItemInstance RING = new ItemInstance(new UUID(0, 3),
        new ContentId("rogueknight:item/gear-stats-fixture"),
        new ItemProperties("Fixture ring", ItemProperties.Rarity.COMMON, 1, ItemProperties.Slot.RING,
            Map.of(), Optional.empty(), Map.of(VITALITY, 8, AGILITY, 4, FAITH, 6)));

    @Test void gearRebuildsMultipleDerivedStatsWithoutHealingWounds() {
        var inv = new Inventory(new Inventory.Snapshot(Map.of(0, RING), List.of()), () -> {});
        var base = checkpoint(73).player();
        var gear = new GearStats();
        var stats = CombatAttributes.forRowan();
        var pools = gear.restore(inv, stats, base);
        var bare = DerivedCombatStats.from(stats.effective());
        int stamina = pools.stamina().current();
        for (int i = 0; i < 4; i++) {
            equipRing(inv);
            gear.rebuild(inv, stats, pools);
            assertEquals(140, pools.health().capacity());
            assertEquals(73, pools.health().current());
            assertEquals(22, pools.focus().current());
            assertEquals(stamina, pools.stamina().current());
            assertTrue(pools.focus().capacity() > bare.focusCapacity());
            assertTrue(DerivedCombatStats.from(stats.effective()).movePixelsPerSecond() > bare.movePixelsPerSecond());

            takeOffRing(inv);
            gear.rebuild(inv, stats, pools);
            assertEquals(100, pools.health().capacity());
            assertEquals(73, pools.health().current());
            assertEquals(bare, DerivedCombatStats.from(stats.effective()));
        }
        pools.health().drain(73);
        equipRing(inv);
        gear.rebuild(inv, stats, pools);
        assertEquals(0, pools.health().current(), "A larger maximum must not revive Rowan");
    }

    @Test void cumulativeAutosavesCannotRestoreHealthClampedByGearEvenAcrossRepeatedToggles() throws Exception {
        var anchor = checkpoint(125);
        var run = new RunProgress(anchor);
        var inv = run.inventory();
        var gear = new GearStats();
        var stats = CombatAttributes.forRowan();
        var pools = gear.restore(inv, stats, anchor.player());
        assertEquals(125, pools.health().current());
        for (int i = 0; i < 3; i++) {
            takeOffRing(inv);
            gear.rebuild(inv, stats, pools);
            assertEquals(100, pools.health().current());
            equipRing(inv);
            gear.rebuild(inv, stats, pools);
            assertEquals(100, pools.health().current());
        }
        pools.health().drain(11);
        boolean wrote = run.autosave().flush(() -> run.snapshot(gear.capCheckpoint(anchor.player()), 20), saved -> {
            var reloaded = SaveCodec.decode(SaveCodec.encode(saved));
            var newInventory = new RunProgress(reloaded).inventory();
            var restored = new GearStats().restore(newInventory, CombatAttributes.forRowan(), reloaded.player());
            assertEquals(140, restored.health().capacity());
            assertEquals(100, restored.health().current(), "Save caps the checkpoint without capturing later fight damage");
            assertEquals(anchor.player().x(), reloaded.player().x());
            assertEquals(anchor.shrine(), reloaded.shrine());
            assertEquals(RING, newInventory.equippedAt(EquipmentSlot.RING_1).orElseThrow());
        });
        assertTrue(wrote);
        assertEquals(100, gear.capCheckpoint(anchor.player()).health(), "Autosave does not replace safe checkpoint");
        pools.restoreAtShrine();
        var rested = new SaveSnapshot.Player(anchor.player().roomId(), anchor.player().x(), anchor.player().y(),
            anchor.player().facing(), ROWAN_BASE, pools.health().current(), 22, 100, 2);
        gear.checkpointWritten();
        assertSame(rested, gear.capCheckpoint(rested));
        assertEquals(140, rested.health());
    }

    private static SaveSnapshot checkpoint(int hp) {
        var fresh = SaveSlots.newRun(73, COTTAGE, 120, 60);
        var p = fresh.player();
        var compatible = new SaveSnapshot.Player(p.roomId(), p.x(), p.y(), p.facing(), ROWAN_BASE, hp, 22, 67, 1);
        var run = new RunProgress(fresh);
        var inv = run.inventory();
        assertTrue(inv.place(new Inventory.GroundItem(RING, new Inventory.Placement(COTTAGE, p.x(), p.y()))));
        assertEquals(Inventory.Pickup.STORED, inv.pickup(COTTAGE, RING.instanceId()));
        equipRing(inv);
        return run.snapshot(compatible, 0);
    }

    private static void equipRing(Inventory inv) {
        assertEquals(Inventory.Transfer.MOVED, inv.equip(0, EquipmentSlot.RING_1, ROWAN_BASE));
    }

    private static void takeOffRing(Inventory inv) {
        assertEquals(Inventory.Transfer.MOVED, inv.unequip(EquipmentSlot.RING_1, ROWAN_BASE));
    }
}

package io.github.nikeschuh.rogueknight.equipment.inventory;

import com.badlogic.gdx.Input;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemCatalog;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;


import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

final class InventoryTest {
    private static final ContentId BLADE = new ContentId("rogueknight:item/ashwick-forge-blade");
    private static final ContentId ROOM = RoomTravel.COURTYARD;
    private static final Inventory.Placement GROUND = new Inventory.Placement(ROOM, 216, 203);

    @Test void fullBagLeavesSameItemAndPositionOnGroundUntilThereIsSpace() {
        var changed = new AtomicInteger();
        var bag = new Inventory(Inventory.Snapshot.EMPTY, changed::incrementAndGet);
        for (int i = 1; i <= Inventory.CAPACITY; i++) {
            assertTrue(bag.place(drop(i)));
            assertEquals(Inventory.Pickup.STORED, bag.pickup(ROOM, item(i).instanceId()));
        }
        var ninth = drop(9);
        assertTrue(bag.place(ninth));
        var full = bag.snapshot();
        int receipts = changed.get();
        assertEquals(Inventory.Pickup.FULL, bag.pickup(ROOM, ninth.item().instanceId()));
        assertEquals(receipts, changed.get());
        assertEquals(full, bag.snapshot());
        assertEquals(java.util.List.of(ninth), bag.groundIn(ROOM));

        assertTrue(bag.drop(3, new Inventory.Placement(RoomTravel.ENTRY, 224, 64)));
        assertEquals(Inventory.Pickup.STORED, bag.pickup(ROOM, ninth.item().instanceId()));
        assertEquals(ninth.item(), bag.at(3).orElseThrow());
        assertTrue(bag.groundIn(ROOM).isEmpty());
        assertEquals(drop(4).item(), bag.groundIn(RoomTravel.ENTRY).get(0).item());
    }

    @Test void moveSwapAndDropTransferWithoutAlteringItemIdentity() {
        var bag = new Inventory(Inventory.Snapshot.EMPTY, () -> {});
        assertTrue(bag.place(drop(1)));
        assertTrue(bag.place(drop(2)));
        assertEquals(Inventory.Pickup.NOT_FOUND, bag.pickup(RoomTravel.ENTRY, item(1).instanceId()));
        assertEquals(Inventory.Pickup.STORED, bag.pickup(ROOM, item(1).instanceId()));
        assertEquals(Inventory.Pickup.STORED, bag.pickup(ROOM, item(2).instanceId()));
        assertFalse(bag.place(drop(1)));
        assertTrue(bag.moveOrSwap(0, 7));
        assertTrue(bag.at(0).isEmpty());
        assertTrue(bag.moveOrSwap(7, 1));
        assertEquals(item(2), bag.at(7).orElseThrow());
        assertEquals(item(1), bag.at(1).orElseThrow());
        assertTrue(bag.drop(1, GROUND));
        assertFalse(bag.drop(1, GROUND));
        assertEquals(java.util.List.of(drop(1)), bag.groundIn(ROOM));
        assertFalse(bag.moveOrSwap(1, 0));
        assertThrows(IllegalArgumentException.class, () -> bag.moveOrSwap(7, Inventory.CAPACITY));
    }

    @Test void noRoomForAnotherGroundDropRetainsTheBagItem() {
        var ground = IntStream.rangeClosed(1, Inventory.MAX_GROUND_ITEMS)
            .mapToObj(InventoryTest::drop).toList();
        var held = item(Inventory.MAX_GROUND_ITEMS + 1);
        var bag = new Inventory(new Inventory.Snapshot(Map.of(0, held), ground),
            () -> fail("A blocked drop must not mutate progress"));
        assertFalse(bag.drop(0, GROUND));
        assertEquals(held, bag.at(0).orElseThrow());
        assertEquals(Inventory.MAX_GROUND_ITEMS, bag.groundIn(ROOM).size());
    }

    @Test void roundTripKeepsItemStatsAndPositionsAndV2LoadsWithNoBag() {
        var initial = SaveSlots.newRun(77, RoomTravel.ENTRY, 224, 64);
        var older = SaveCodec.encode(initial).replace("\"version\":" + SaveSnapshot.CURRENT_VERSION, "\"version\":2");
        var migrated = SaveCodec.decodeWithVersion(older);
        assertEquals(2, migrated.originalVersion());
        assertEquals(Inventory.Snapshot.EMPTY, migrated.snapshot().inventory());
        assertEquals(SaveSnapshot.CURRENT_VERSION, migrated.snapshot().version());
        var run = new RunProgress(migrated.snapshot());
        assertTrue(run.inventory().place(drop(2)));
        assertTrue(run.inventory().place(drop(1)));
        run.inventory().pickup(ROOM, item(2).instanceId());
        run.inventory().moveOrSwap(0, 7);
        assertTrue(run.autosave().pending());
        var save = run.snapshot(initial.player(), 0);
        var text = SaveCodec.encode(save);
        assertEquals(save, SaveCodec.decode(text));
        var loaded = new RunProgress(SaveCodec.decode(text));
        assertEquals(item(2), loaded.inventory().at(7).orElseThrow());
        assertEquals(java.util.List.of(drop(1)), loaded.inventory().groundIn(ROOM));
        assertThrows(IllegalArgumentException.class,
            () -> new Inventory.Snapshot(Map.of(3, item(1)), java.util.List.of(drop(1))));
    }

    @Test void inventoryFocusFencesWorldActionsAndPanelMovesDropsAndCloses() {
        var input = new ActionInput();
        var bag = new Inventory(new Inventory.Snapshot(Map.of(0, item(1), 1, item(2)), java.util.List.of()), () -> {});
        var panel = new InventoryPanel();
        input.keyDown(Input.Keys.I);
        assertTrue(input.takePress(Action.INVENTORY));
        input.focus(ActionInput.Focus.INVENTORY);
        assertEquals(InventoryPanel.Result.OPEN, panel.update(input, 1280, 720, bag, GROUND, CombatAttributes.ROWAN_BASE));
        input.keyUp(Input.Keys.I);
        tap(input, Input.Keys.SPACE);
        assertFalse(input.takePress(Action.DODGE));
        tap(input, Input.Keys.ENTER);
        assertEquals(InventoryPanel.Result.OPEN, panel.update(input, 1280, 720, bag, GROUND, CombatAttributes.ROWAN_BASE));
        tap(input, Input.Keys.RIGHT);
        tap(input, Input.Keys.ENTER);
        assertEquals(InventoryPanel.Result.CHANGED, panel.update(input, 1280, 720, bag, GROUND, CombatAttributes.ROWAN_BASE));
        assertEquals(item(1), bag.at(1).orElseThrow());
        tap(input, Input.Keys.FORWARD_DEL);
        assertEquals(InventoryPanel.Result.CHANGED, panel.update(input, 1280, 720, bag, GROUND, CombatAttributes.ROWAN_BASE));
        assertEquals(java.util.List.of(drop(1)), bag.groundIn(ROOM));
        tap(input, Input.Keys.I);
        assertEquals(InventoryPanel.Result.CLOSE, panel.update(input, 1280, 720, bag, GROUND, CombatAttributes.ROWAN_BASE));
    }

    private static void tap(ActionInput input, int key) { input.keyDown(key); input.keyUp(key); }

    private static Inventory.GroundItem drop(int i) { return new Inventory.GroundItem(item(i), GROUND); }

    private static ItemInstance item(int i) {
        return ItemCatalog.loadBundled().require(BLADE).instantiate(new UUID(0, i));
    }
}

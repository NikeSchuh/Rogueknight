package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.ui.TitleMenu;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SlotMutationTest {
    @TempDir Path temp;

    private SaveSlots slots() { return new SaveSlots(temp.resolve("slot.json"), Clock.systemUTC()); }
    private SaveSnapshot run(long seed) { return SaveSlots.newRun(seed, RoomTravel.ENTRY, 224, 64); }

    private Map<String, String> allFiles() throws IOException {
        var result = new TreeMap<String, String>();
        try (var paths = Files.walk(temp)) {
            for (var path : paths.filter(Files::isRegularFile).toList()) {
                result.put(temp.relativize(path).toString(), Files.readString(path));
            }
        }
        return result;
    }

    @Test
    void cancellingEitherPromptLeavesEveryPrimaryAndBackupByteUntouched() throws IOException {
        var slots = slots();
        for (int i = 1; i <= 3; i++) {
            slots.createNew(i, run(i));
            slots.write(i, run(i + 10));
        }
        var original = allFiles();
        var menu = new TitleMenu();
        for (var action : TitleMenu.SlotAction.values()) {
            menu.confirm(action, 2);
            assertTrue(slots.revision(2).occupied());
            assertFalse(menu.confirmation().destructiveSelected());
            menu.cancelConfirmation();
            assertNull(menu.confirmation());
            assertEquals(original, allFiles());
        }
    }

    @Test
    void confirmedOverwriteKeepsLastGoodBackupAndDeleteRemovesOnlySelectedSlot() throws IOException {
        var slots = slots();
        slots.createNew(1, run(1));
        slots.createNew(2, run(2));
        slots.write(2, run(12));
        slots.overwrite(1, run(3), slots.revision(1));
        assertEquals(3L, slots.load(1).orElseThrow().snapshot().seed());
        assertEquals(1L, SaveCodec.decode(Files.readString(temp.resolve("slot.json.bak"))).seed());
        var other = allFiles().entrySet().stream().filter(e -> e.getKey().startsWith("slot-2")).toList();
        slots.delete(1, slots.revision(1));
        assertTrue(slots.load(1).isEmpty());
        assertEquals(other, allFiles().entrySet().stream().toList());
        // Also works when a broken/missing primary left only its backup.
        Files.delete(temp.resolve("slot-2.json"));
        slots.delete(2, slots.revision(2));
        assertTrue(slots.load(2).isEmpty());
    }

    @Test
    void changedSlotsAndUnknownVersionsAreNeverSilentlyOverwritten() throws IOException {
        var slots = slots();
        slots.createNew(1, run(1));
        var revision = slots.revision(1);
        slots.write(1, run(2));
        var current = allFiles();
        assertThrows(SaveStore.SlotChanged.class, () -> slots.delete(1, revision));
        assertThrows(SaveStore.SlotChanged.class, () -> slots.overwrite(1, run(3), revision));
        assertEquals(current, allFiles());
        var path = temp.resolve("slot.json");
        var future = Files.readString(path).replace("\"version\":" + SaveSnapshot.CURRENT_VERSION, "\"version\":99");
        assertNotEquals(Files.readString(path), future);
        Files.writeString(path, future);
        assertThrows(IOException.class, () -> slots.overwrite(1, run(3), slots.revision(1)));
        assertEquals(future, Files.readString(path));
    }
}

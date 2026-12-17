package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

final class SaveSlotsTest {
    @TempDir Path temp;
    private static final Instant SAVED = Instant.parse("2026-12-17T05:30:25Z");
    private static final ContentId ENTRY = new ContentId("rogueknight:room/ashwick-entry");
    private static final ContentId YARD = new ContentId("rogueknight:room/ashwick-courtyard");

    @Test
    void creatingAndWritingSlotTwoCannotModifySlotOneOrItsBackup() throws IOException {
        var path = temp.resolve("slot.json");
        var store = new SaveSlots(path, Clock.fixed(SAVED, ZoneOffset.UTC));
        store.openOrCreate(1, SaveSlots.newRun(1, ENTRY, 224, 64));
        store.write(1, SaveSlots.newRun(2, ENTRY, 224, 64));
        byte[] first = Files.readAllBytes(path);
        var backupPath = temp.resolve("slot.json.bak");
        byte[] firstBackup = Files.readAllBytes(backupPath);

        var second = store.openOrCreate(2, SaveSlots.newRun(3, YARD, 192, 224));
        assertEquals(3L, second.seed());
        assertTrue(second.discoveredFacts().isEmpty());
        assertEquals(3L, store.openOrCreate(2, SaveSlots.newRun(97, ENTRY, 224, 64)).seed());
        var progressed = new RunProgress(second).snapshot(second.player(), 210);
        store.write(2, progressed);

        assertArrayEquals(first, Files.readAllBytes(path));
        assertArrayEquals(firstBackup, Files.readAllBytes(backupPath));
        assertEquals(2L, store.load(1).orElseThrow().snapshot().seed());
        assertEquals(210, store.load(2).orElseThrow().snapshot().playTicks());
        var rows = store.list();
        assertEquals(3, rows.size());
        assertEquals(YARD, rows.get(1).room());
        assertEquals(210, rows.get(1).playTicks());
        assertEquals(SAVED, rows.get(1).savedAt());
        assertFalse(rows.get(2).occupied());
    }

    @Test
    void unsupportedFirstSlotDoesNotBlockCreationElsewhere() throws IOException {
        var path = temp.resolve("slot.json");
        var store = new SaveSlots(path, Clock.fixed(SAVED, ZoneOffset.UTC));
        Files.writeString(path, "{\"version\":99,\"keep\":true}");
        byte[] original = Files.readAllBytes(path);
        assertTrue(store.list().get(0).notice().blocksPlay());
        assertThrows(IOException.class, () -> store.openOrCreate(1, SaveSlots.newRun(1, ENTRY, 224, 64)));
        assertNotNull(store.openOrCreate(3, SaveSlots.newRun(3, ENTRY, 224, 64)));
        assertArrayEquals(original, Files.readAllBytes(path));
    }
}

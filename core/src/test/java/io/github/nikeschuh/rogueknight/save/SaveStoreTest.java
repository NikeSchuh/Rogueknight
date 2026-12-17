package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.save.SaveStore.Source;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class SaveStoreTest {
    @TempDir Path temp;

    @Test
    void interruptionBeforeAtomicReplaceRecoversPreviousSnapshotOnFreshStore() throws IOException {
        var slot = temp.resolve("slot.json");
        var first = snapshot(41);
        var second = snapshot(42);
        var store = new SaveStore(slot);
        assertTrue(store.load().isEmpty());
        store.write(first);

        var interrupted = assertThrows(IOException.class,
            () -> store.write(second, () -> { throw new IOException("simulated interruption"); }));
        assertEquals("simulated interruption", interrupted.getMessage());
        assertEquals(new SaveStore.Loaded(first, Source.PRIMARY), new SaveStore(slot).load().orElseThrow());

        var orphan = temp.resolve("slot.json.abandoned.pending");
        Files.writeString(orphan, "{\"version\":1,\"seed\":\"42\"", StandardCharsets.UTF_8);
        assertEquals(new SaveStore.Loaded(first, Source.PRIMARY), new SaveStore(slot).load().orElseThrow());
        try (var files = Files.list(temp)) {
            assertEquals(1, files.filter(path -> path.toString().endsWith(".pending")).count());
        }
    }

    @Test
    void corruptionFallsBackToLastGoodWithoutRotatingBadBytesIntoBackup() throws IOException {
        var slot = temp.resolve("slot.json");
        var backup = temp.resolve("slot.json.bak");
        var store = new SaveStore(slot);
        var first = snapshot(70);
        var second = snapshot(71);
        var third = snapshot(72);
        store.write(first);
        store.write(second);
        assertEquals(new SaveStore.Loaded(second, Source.PRIMARY), store.load().orElseThrow());
        assertEquals(first, SaveCodec.decode(Files.readString(backup)));

        Files.writeString(slot, "{bad");
        assertEquals(new SaveStore.Loaded(first, Source.BACKUP), new SaveStore(slot).load().orElseThrow());
        assertEquals("{bad", Files.readString(slot), "fallback is non-destructive");
        store.write(third);
        assertEquals(third, store.load().orElseThrow().snapshot());
        assertEquals(first, SaveCodec.decode(Files.readString(backup)));
        Files.delete(slot);
        assertEquals(Source.BACKUP, new SaveStore(slot).load().orElseThrow().source());
    }

    @Test
    void newerPrimaryIsNeverOverwrittenOrSilentlyRolledBack() throws IOException {
        var slot = temp.resolve("slot.json");
        var store = new SaveStore(slot);
        store.write(snapshot(1));
        store.write(snapshot(2));
        String newer = SaveCodec.encode(snapshot(3)).replace("\"version\":" + SaveSnapshot.CURRENT_VERSION, "\"version\":99");
        Files.writeString(slot, newer);
        assertTrue(assertThrows(IOException.class, store::load).getMessage().contains("unsupported save version 99"));
        assertThrows(IOException.class, () -> store.write(snapshot(4)));
        assertEquals(newer, Files.readString(slot));
    }

    private SaveSnapshot snapshot(long seed) throws IOException {
        try (var input = getClass().getResourceAsStream("/saves/minimal-v1.json")) {
            assertNotNull(input);
            var fixture = SaveCodec.decode(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            return new SaveSnapshot(fixture.version(), seed, fixture.shrine(), fixture.player(),
                fixture.equipment(), fixture.worldFlags(), fixture.discoveredFacts(), fixture.exploration());
        }
    }
}

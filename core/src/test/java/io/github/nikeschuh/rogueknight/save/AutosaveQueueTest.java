package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AutosaveQueueTest {
    @TempDir Path temp;
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    @Test
    void immediateQuitFlushesCommittedProgressAndResumesAtLastSafeAnchor() throws IOException {
        var path = temp.resolve("slot.json");
        var store = new SaveSlots(path, Clock.systemUTC());
        var anchor = store.openOrCreate(1, SaveSlots.newRun(73, RoomTravel.ENTRY, 224, 64));
        var progress = new RunProgress(anchor);
        var fact = id("fact/embers");
        var decision = id("choice/ember-keeper");
        var selected = id("choice/ember-keeper/bank");
        var alternative = id("choice/ember-keeper/tend");
        var clear = id("flag/vault-cleared");

        progress.visit(RoomTravel.COURTYARD, 4, 3);
        assertFalse(progress.autosave().pending(), "ordinary movement does not request an autosave");
        progress.discover(fact);
        assertTrue(progress.commitChoice(decision, selected));
        progress.clearDungeon(clear);

        var writes = new AtomicInteger();
        assertTrue(progress.autosave().flush(() -> progress.autosaveSnapshot(anchor, 23), snapshot -> {
            writes.incrementAndGet();
            store.write(1, snapshot);
        }));
        assertEquals(1, writes.get());
        assertFalse(progress.autosave().pending());

        var loaded = new SaveSlots(path, Clock.systemUTC()).load(1).orElseThrow().snapshot();
        assertEquals(anchor.player(), loaded.player(), "autosave must not serialize combat state");
        assertEquals(anchor.shrine(), loaded.shrine());
        assertEquals(23, loaded.playTicks());
        assertTrue(loaded.discoveredFacts().contains(fact));
        assertTrue(loaded.worldFlags().get(clear));
        assertTrue(loaded.worldFlags().get(selected));
        assertFalse(loaded.worldFlags().containsKey(alternative));
        assertTrue(loaded.exploration().get(RoomTravel.COURTYARD).contains(new SaveSnapshot.Tile(4, 3)));
        var resumed = new RunProgress(loaded);
        resumed.discover(fact);
        resumed.clearDungeon(clear);
        assertFalse(resumed.commitChoice(decision, alternative));
        assertFalse(resumed.autosave().pending());
    }

    @Test
    void failedWriteKeepsTheRequestUntilItSucceeds() throws IOException {
        var anchor = SaveSlots.newRun(73, RoomTravel.ENTRY, 224, 64);
        var progress = new RunProgress(anchor);
        progress.discover(id("fact/a"));
        assertTrue(progress.autosave().pending(), "discovery queues by itself");
        assertThrows(IOException.class, () -> progress.autosave().flush(() -> progress.autosaveSnapshot(anchor, 0),
            snapshot -> { throw new IOException("test write failure"); }));
        assertTrue(progress.autosave().pending());
        assertTrue(progress.autosave().flush(() -> progress.autosaveSnapshot(anchor, 0), snapshot -> {}));
        assertFalse(progress.autosave().pending());
        progress.clearDungeon(id("flag/new-clear"));
        assertTrue(progress.autosave().pending(), "a dungeon clear queues by itself");
        progress.autosave().saved();
        assertTrue(progress.commitChoice(id("choice/example"), id("choice/example/accepted")));
        assertTrue(progress.autosave().pending(), "a choice queues by itself");
    }
}

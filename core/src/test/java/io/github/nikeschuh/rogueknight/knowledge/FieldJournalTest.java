package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FieldJournalTest {
    private static final ContentId FACT = id("fact/ashwick-brazier");
    private static final ContentId EMBERS = id("source/ashwick-embers");
    private static final ContentId SLATE = id("source/ashwick-keeper-slate");
    private static final ContentId FOE = id("enemy/bellguard");
    private static final ContentId COURT = id("room/ashwick-courtyard");
    private final io.github.nikeschuh.rogueknight.content.ContentCatalog catalog = ContentLoader.loadBundled();
    private final io.github.nikeschuh.rogueknight.save.SaveSnapshot start = SaveSlots.newRun(86, RoomTravel.ENTRY, 224, 64);

    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    private List<FieldJournal.Entry> entries(RunProgress run) {
        return FieldJournal.entries(catalog, run, room -> room.equals(COURT) ? "Courtyard" : "Entry");
    }

    private RunProgress roundTrip(RunProgress run) {
        return new RunProgress(SaveCodec.decode(SaveCodec.encode(run.snapshot(start.player(), 10))));
    }

    @Test
    void filtersUnobservedFactsEnemiesAndSourceLocations() {
        var run = new RunProgress(start);
        assertTrue(entries(run).isEmpty());
        assertFalse(run.readEntry(FACT));
        FactReveal.inspect(catalog, run, SLATE, RoomTravel.ENTRY);
        assertEquals(1, entries(run).size());
        var note = entries(run).get(0);
        assertEquals(List.of("Ashwick keeper's slate | Entry"), note.sources());
        assertTrue(note.unread());

        assertTrue(run.observeEnemy(FOE, COURT));
        assertEquals(List.of(FOE, FACT), entries(run).stream().map(FieldJournal.Entry::id).toList());
        assertEquals(List.of("First sighting | Courtyard"), entries(run).get(0).sources());
        assertFalse(run.observeEnemy(FOE, RoomTravel.ENTRY));
        assertTrue(entries(new RunProgress(start)).isEmpty(), "a second save with the same seed remains empty");
    }

    @Test
    void openingNoteAndFindingAdditionalEvidencePersistWithoutDuplicateEntries() {
        var run = new RunProgress(start);
        FactReveal.inspect(catalog, run, EMBERS, RoomTravel.ENTRY);
        assertTrue(run.readEntry(FACT));
        run = roundTrip(run);
        assertFalse(entries(run).get(0).unread());
        assertFalse(run.readEntry(FACT));
        assertFalse(run.autosave().pending());
        assertTrue(FactReveal.inspect(catalog, run, SLATE, RoomTravel.ENTRY).discovered().isEmpty());
        assertTrue(run.autosave().pending());
        run = roundTrip(run);
        assertEquals(1, entries(run).size());
        assertEquals(2, entries(run).get(0).sources().size());
        assertTrue(entries(run).get(0).unread());
        FactReveal.inspect(catalog, run, SLATE, RoomTravel.ENTRY);
        assertFalse(run.autosave().pending(), "re-inspecting recorded evidence leaves the save untouched");
    }

    @Test
    void legacyFactDoesNotInventAVisitedSourceAndEnemyReadStateRoundTrips() {
        var run = new RunProgress(start);
        run.discover(FACT);
        run = roundTrip(run);
        assertEquals(List.of(), entries(run).get(0).sources());
        assertTrue(run.observeEnemy(FOE, COURT));
        assertTrue(run.readEntry(FOE));
        run = roundTrip(run);
        assertFalse(entries(run).get(0).unread());
        assertTrue(entries(run).get(1).unread());
    }

    @Test
    void enemyRequiresViewportAndClearSight() {
        var player = new Point(15, 15);
        var target = new Point(35, 15);
        assertFalse(FieldJournal.canObserve(player, target, 0, 0, 32, 32, List.of()));
        assertFalse(FieldJournal.canObserve(player, target, 0, 0, 48, 32, List.of(new Bounds(24, 10, 4, 10))));
        assertTrue(FieldJournal.canObserve(player, target, 0, 0, 48, 32, List.of(new Bounds(24, 20, 4, 10))));
    }
}

package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FactRevealTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    @Test
    void twoSourcesRevealOneFactAcrossSaveAndReload() {
        var catalog = ContentLoader.loadBundled();
        var starter = SaveSlots.newRun(85, RoomTravel.ENTRY, 224, 64);
        var facts = new RunProgress(starter);
        var factId = id("fact/ashwick-brazier");
        var first = FactReveal.inspect(catalog, facts, id("source/ashwick-embers"));
        assertEquals(1, first.discovered().size());
        var record = first.discovered().get(0);
        assertEquals(factId, record.id());
        assertEquals(FactRecord.Category.WORLD, record.category());
        assertTrue(record.interpretation().isPresent());
        assertTrue(facts.autosave().pending());

        var stored = SaveCodec.decode(SaveCodec.encode(facts.snapshot(starter.player(), 12)));
        var loaded = new RunProgress(stored);
        var second = FactReveal.inspect(catalog, loaded, id("source/ashwick-keeper-slate"));
        assertNotEquals(first.source(), second.source());
        assertEquals(List.of(record), second.knownHere());
        assertTrue(second.discovered().isEmpty());
        assertFalse(loaded.autosave().pending(), "a second source is not a new discovery");
        assertEquals(Set.of(factId), loaded.discoveries());
        assertEquals(Set.of(factId), stored.discoveredFacts());
        assertTrue(catalog.fact(id("fact/bellguard-windup")).orElseThrow().interpretation().isEmpty());
    }

    @Test
    void eitherSourceCanBeFirstAndACleanRunDoesNotInheritKnowledge() {
        var catalog = ContentLoader.loadBundled();
        var starter = SaveSlots.newRun(85, RoomTravel.ENTRY, 224, 64);
        var left = new RunProgress(starter);
        FactReveal.inspect(catalog, left, id("source/ashwick-embers"));
        var right = new RunProgress(starter);
        assertTrue(right.discoveries().isEmpty());
        assertEquals(1, FactReveal.inspect(catalog, right, id("source/ashwick-keeper-slate")).discovered().size());
        assertEquals(left.discoveries(), right.discoveries());
    }

    @Test
    void rejectsUnresolvedOrRepeatedSourceReferencesWithTheirRecordName() {
        String record = """
            [{"type":"fact-source","id":"test:slate","name":"Slate"},
             {"type":"fact","id":"test:embers","name":"Embers","category":"world",
              "sources":["test:source"],"observation":"Something is warm."}]
            """;
        var unknown = assertThrows(IllegalArgumentException.class,
            () -> ContentLoader.load(List.of(new ContentLoader.Source("test-facts.json", record))));
        assertTrue(unknown.getMessage().contains("test-facts.json record 'Embers'"));
        assertTrue(unknown.getMessage().contains("unresolved fact source"));
        var repeated = record.replace("\"test:source\"", "\"test:slate\",\"test:slate\"");
        var duplicate = assertThrows(IllegalArgumentException.class,
            () -> ContentLoader.load(List.of(new ContentLoader.Source("test-facts.json", repeated))));
        assertTrue(duplicate.getMessage().contains("duplicate fact source"));
    }
}

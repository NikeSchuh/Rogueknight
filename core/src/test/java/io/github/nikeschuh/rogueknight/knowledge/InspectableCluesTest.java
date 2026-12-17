package io.github.nikeschuh.rogueknight.knowledge;

import com.badlogic.gdx.utils.XmlReader;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InspectableCluesTest {
    private static final ContentId SEAL = new ContentId("rogueknight:fact/ashwick-defaced-watch-seal");
    private record Clue(String map, String object, ContentId room) {}

    @Test
    void bothAuthoredCluesShareOneFactAndPersistTheirOwnLocationsInEitherOrder() throws Exception {
        var entry = new Clue("ashwick-entry", "watch-tablet", RoomTravel.ENTRY);
        var court = new Clue("ashwick-courtyard", "watch-plaque", RoomTravel.COURTYARD);
        var catalog = ContentLoader.loadBundled();
        var initial = SaveSlots.newRun(88, RoomTravel.ENTRY, 224, 64);
        for (var order : List.of(List.of(entry, court), List.of(court, entry))) {
            var run = new RunProgress(initial);
            for (int i = 0; i < order.size(); i++) {
                var clue = order.get(i);
                var source = sourceOf(clue);
                var seen = FactReveal.inspect(catalog, run, source, clue.room());
                assertEquals(List.of(SEAL), seen.knownHere().stream().map(FactRecord::id).toList());
                assertEquals(1 - i, seen.discovered().size());
                assertTrue(run.autosave().pending());
                run = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.snapshot(initial.player(), 10))));
                FactReveal.inspect(catalog, run, source, clue.room());
                assertFalse(run.autosave().pending());
            }
            var journal = FieldJournal.entries(catalog, run, ContentId::value);
            assertEquals(1, journal.size());
            assertEquals(2, journal.get(0).sources().size());
        }
    }

    private ContentId sourceOf(Clue clue) throws Exception {
        try (var stream = getClass().getResourceAsStream("/maps/" + clue.map() + ".tmx")) {
            assertNotNull(stream);
            var map = new XmlReader().parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            for (var group : map.getChildrenByName("objectgroup")) {
                if (!group.getAttribute("name").equals("interactables")) continue;
                for (var object : group.getChildrenByName("object")) {
                    if (!object.getAttribute("name").equals(clue.object())) continue;
                    for (var property : object.getChildByName("properties").getChildrenByName("property")) {
                        if (property.getAttribute("name").equals("factSource")) return new ContentId(property.getAttribute("value"));
                    }
                }
            }
        }
        throw new AssertionError("Missing clue: " + clue.object());
    }
}

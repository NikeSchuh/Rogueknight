package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class MorningDialogueTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    private static final ContentId BEDSIDE = id("choice/bedside-dream");
    private static final ContentId KIT = id("choice/elin-investigation-kit");
    private static final ContentId PLANS = id("dialogue/morning/plans");
    private static final ContentId CHOOSE = id("dialogue/morning/choose");
    private static final List<String> BEDSIDE_REPLIES = List.of("confide", "dismiss", "ask-bell");
    private static final List<String> KIT_REPLIES = List.of("handbell", "chalk");

    @Test
    void allSixPathsPersistExactlyOneToolForElinAndDoNotAwardLoot() {
        var catalog = ContentLoader.loadBundled();
        var offers = catalog.dialogueNode(CHOOSE).orElseThrow();
        for (int bedside = 0; bedside < BEDSIDE_REPLIES.size(); bedside++) {
            for (int kit = 0; kit < KIT_REPLIES.size(); kit++) {
                var fresh = SaveSlots.newRun(92, RoomTravel.COTTAGE, 120, 60);
                var run = new RunProgress(fresh);
                var dialogue = toBedsideChoice(catalog, run);
                assertFalse(run.flag(BEDSIDE));
                assertFalse(run.flag(KIT));

                assertTrue(dialogue.confirm(bedside));
                assertEquals(id("choice/bedside-dream/" + BEDSIDE_REPLIES.get(bedside)),
                    run.outcomes().selected(BEDSIDE).orElseThrow());
                assertTrue(dialogue.confirm(0));
                assertEquals(PLANS, dialogue.currentNode());
                assertTrue(dialogue.confirm(0));
                assertEquals(CHOOSE, dialogue.currentNode());
                assertEquals(List.of("Take the handbell.", "Take the chalk."), dialogue.page().replies());
                assertFalse(run.flag(KIT), "Hearing the offer does not choose a tool");

                assertTrue(dialogue.confirm(kit));
                assertEquals(id("dialogue/morning/" + KIT_REPLIES.get(kit) + "-elin"), dialogue.currentNode());
                assertEquals(id("speaker/elin"), dialogue.page().portrait());
                assertFalse(dialogue.confirm(0));
                assertTrue(run.autosave().pending());

                var chosen = id("choice/elin-investigation-kit/" + KIT_REPLIES.get(kit));
                var rejected = id("choice/elin-investigation-kit/" + KIT_REPLIES.get(1 - kit));
                var snapshot = run.autosaveSnapshot(fresh, 12);
                assertEquals(fresh.inventory(), snapshot.inventory(), "Elin's tools are not Rowan's loot");
                assertEquals(fresh.equipment(), snapshot.equipment());
                assertEquals(fresh.discoveredFacts(), snapshot.discoveredFacts());
                var restored = new RunProgress(SaveCodec.decode(SaveCodec.encode(snapshot)));
                assertEquals(chosen, restored.outcomes().selected(KIT).orElseThrow());
                assertFalse(restored.outcomes().test(rejected));
                assertFalse(restored.commitDialogueChoice(offers, offers.replies().get(1 - kit)));

                var replay = toBedsideChoice(catalog, restored);
                for (int i = 0; i < 3; i++) assertTrue(replay.confirm(0));
                assertEquals(CHOOSE, replay.currentNode());
                assertEquals(List.of("Replay: " + offers.replies().get(kit).text()), replay.page().replies());
                assertTrue(replay.confirm(0));
                assertEquals(id("dialogue/morning/" + KIT_REPLIES.get(kit) + "-elin"), replay.currentNode());
                assertFalse(replay.confirm(0));
                assertFalse(restored.autosave().pending(), "Replaying an old conversation doesn't resave");
                assertEquals(snapshot.worldFlags(), restored.worldFlags());
            }
        }
    }

    @Test
    void standaloneMorningPreviewFitsTheLargestFont() throws IOException {
        var report = new ByteArrayOutputStream();
        try (var out = new PrintStream(report, true, StandardCharsets.UTF_8)) {
            assertEquals(0, DialoguePreview.run(new String[] { "--start=" + PLANS.value() }, out),
                () -> report.toString(StandardCharsets.UTF_8));
            assertTrue(report.toString(StandardCharsets.UTF_8).contains("4 states, 2 endings, 0 overflow warning(s)"));
        }
    }

    private static DialogueConversation toBedsideChoice(ContentCatalog catalog, RunProgress run) {
        var scene = new DialogueConversation(catalog, id("dialogue/bedside/wake"), run);
        for (int line = 0; line < 9; line++) assertTrue(scene.confirm(0));
        assertEquals(id("dialogue/bedside/choose"), scene.currentNode());
        return scene;
    }
}

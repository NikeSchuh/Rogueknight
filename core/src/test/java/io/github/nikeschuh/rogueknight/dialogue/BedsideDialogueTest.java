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
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class BedsideDialogueTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    private static final ContentId START = id("dialogue/bedside/wake");
    private static final ContentId CHOICE = id("choice/bedside-dream");
    private static final List<String> OPTIONS = List.of("confide", "dismiss", "ask-bell");
    private static final List<String> ANSWERS = List.of("confide-elin", "dismiss-elin", "bell-elin");

    @Test
    void allThreeBranchesTellTwelveLinesAndPersistOnlyTheChosenReply() {
        var catalog = ContentLoader.loadBundled();
        var answers = new HashSet<String>();
        assertEquals(13, catalog.dialogueNodes().keySet().stream()
            .filter(node -> node.value().startsWith("rogueknight:dialogue/bedside/")).count());

        for (int selectedIndex = 0; selectedIndex < OPTIONS.size(); selectedIndex++) {
            var fresh = SaveSlots.newRun(92, RoomTravel.ENTRY, 224, 64);
            var run = new RunProgress(fresh);
            var original = advanceToChoice(catalog, run);
            var choiceNode = catalog.dialogueNode(original.currentNode()).orElseThrow();
            assertEquals(OPTIONS, choiceNode.replies().stream().map(DialogueNode.Reply::id).toList());
            assertEquals(3, original.page().replies().size());
            assertFalse(run.flag(CHOICE));
            assertFalse(run.autosave().pending(), "Reading the opening is not a commitment");

            assertTrue(original.confirm(selectedIndex));
            assertTrue(run.autosave().pending());
            var selected = id("choice/bedside-dream/" + OPTIONS.get(selectedIndex));
            assertEquals(selected, run.outcomes().selected(CHOICE).orElseThrow());
            assertEquals(id("dialogue/bedside/" + ANSWERS.get(selectedIndex)), original.currentNode());
            assertEquals(id("speaker/elin"), original.page().portrait());
            assertTrue(answers.add(original.page().line()), "Each answer needs a distinct response");
            assertTrue(original.confirm(0), "The response leads to Elin’s morning plans");
            assertEquals(id("dialogue/morning/plans"), original.currentNode());

            var snapshot = run.autosaveSnapshot(fresh, 10);
            var restored = new RunProgress(SaveCodec.decode(SaveCodec.encode(snapshot)));
            assertEquals(selected, restored.outcomes().selected(CHOICE).orElseThrow());
            for (int i = 0; i < OPTIONS.size(); i++) {
                if (i != selectedIndex) assertFalse(restored.commitDialogueChoice(choiceNode, choiceNode.replies().get(i)));
            }

            var replay = advanceToChoice(catalog, restored);
            assertEquals(List.of("Replay: " + choiceNode.replies().get(selectedIndex).text()), replay.page().replies());
            assertTrue(replay.confirm(0));
            assertEquals(id("dialogue/bedside/" + ANSWERS.get(selectedIndex)), replay.currentNode());
            assertTrue(replay.confirm(0));
            assertEquals(id("dialogue/morning/plans"), replay.currentNode());
            assertFalse(restored.autosave().pending(), "The spent reply produces no additional effects on replay");
            assertEquals(snapshot.worldFlags(), restored.worldFlags());
            assertEquals(snapshot.discoveredFacts(), restored.discoveries());
        }
    }

    @Test
    void allBedsideLinesFitTheMaximumTextScale() throws IOException {
        var report = new ByteArrayOutputStream();
        try (var out = new PrintStream(report, true, StandardCharsets.UTF_8)) {
            assertEquals(0, DialoguePreview.run(new String[] { "--start=" + START.value() }, out),
                () -> report.toString(StandardCharsets.UTF_8));
            assertTrue(report.toString(StandardCharsets.UTF_8).contains("25 states, 6 endings, 0 overflow warning(s)"));
        }
    }

    private static DialogueConversation advanceToChoice(ContentCatalog catalog, RunProgress run) {
        var scene = new DialogueConversation(catalog, START, run);
        for (int line = 0; line < 9; line++) {
            assertEquals(List.of("Continue"), scene.page().replies());
            assertTrue(scene.confirm(0));
        }
        assertEquals(id("dialogue/bedside/choose"), scene.currentNode());
        return scene;
    }
}

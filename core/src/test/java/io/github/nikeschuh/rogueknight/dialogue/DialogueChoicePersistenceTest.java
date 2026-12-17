package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DialogueChoicePersistenceTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    @Test
    void selectionAndRewardCommitTogetherAndCannotBeReplayedOrChangedAcrossReload() {
        var save = SaveSlots.newRun(92, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(save);
        var start = id("dialogue/hearth-thread/ask");
        var choice = id("choice/elin-hearth-thread");
        var selected = id("choice/elin-hearth-thread/ask-about-ashwick");
        var reward = id("fact/elin-hearth-signal");
        run.discover(id("fact/ashwick-brazier"));
        run.commitChoice(id("choice/ashwick-brazier"), id("choice/ashwick-brazier/bank"));
        run.autosave().saved();

        var catalog = ContentLoader.loadBundled();
        var graph = new DialogueConversation(catalog, start, run);
        assertFalse(run.flag(choice));
        assertFalse(run.knowsFact(reward));
        assertFalse(run.autosave().pending());
        assertTrue(graph.confirm(0));
        assertTrue(run.autosave().pending());
        var firstWrite = run.autosaveSnapshot(save, 10);
        assertTrue(firstWrite.worldFlags().get(choice));
        assertTrue(firstWrite.worldFlags().get(selected));
        assertTrue(firstWrite.discoveredFacts().contains(reward));
        var loaded = new RunProgress(SaveCodec.decode(SaveCodec.encode(firstWrite)));
        var replay = new DialogueConversation(catalog, start, loaded);
        assertEquals(1, replay.page().replies().size());
        assertTrue(replay.page().replies().get(0).startsWith("Replay:"));
        assertTrue(replay.confirm(0));
        assertFalse(replay.confirm(0));
        assertFalse(loaded.autosave().pending());
        assertEquals(firstWrite.worldFlags(), loaded.worldFlags());
        assertEquals(firstWrite.discoveredFacts(), loaded.discoveries());
        var node = catalog.dialogueNode(start).orElseThrow();
        assertFalse(loaded.commitDialogueChoice(node, node.replies().get(1)));
    }

    @Test
    void replayCannotReapplyAnEffectEvenAfterItsTargetFlagHasBeenCleared() {
        var fresh = SaveSlots.newRun(92, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(fresh);
        var start = id("dialogue/hearth-thread/ask");
        var asked = id("flag/asked-about-ashwick");
        var explained = id("flag/elin-explained-thread");
        var catalog = ContentLoader.loadBundled();
        run.discover(id("fact/ashwick-brazier"));
        run.commitChoice(id("choice/ashwick-brazier"), id("choice/ashwick-brazier/bank"));
        new DialogueConversation(catalog, start, run).confirm(0);
        assertTrue(run.flag(asked));
        assertTrue(run.flag(explained));

        run.dialogueFlag(asked, false);
        run.dialogueFlag(explained, false);
        run.autosave().saved();
        assertTrue(new DialogueConversation(catalog, start, run).confirm(0));
        assertFalse(run.flag(asked));
        assertFalse(run.flag(explained));
        assertFalse(run.autosave().pending());
    }
}

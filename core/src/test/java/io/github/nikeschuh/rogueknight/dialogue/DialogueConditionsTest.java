package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DialogueConditionsTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    private static final ContentId NODE = id("dialogue/hearth-thread/ask");
    private static final ContentId FACT = id("fact/ashwick-brazier");
    private static final ContentId DECISION = id("choice/ashwick-brazier");
    private static final ContentId BANK = id("choice/ashwick-brazier/bank");
    private static final ContentId TEND = id("choice/ashwick-brazier/tend");
    private static final Map<ContentId, ContentId> SWORD = Map.of(id("slot/weapon"), id("item/starter-sword"));

    @Test
    void knowsOnlyTheCurrentSaveAndMatchesExactDecisionAndEquippedItem() {
        var catalog = ContentLoader.loadBundled();
        var node = catalog.dialogueNode(NODE).orElseThrow();
        assertTrue(node.availableReplies(new DialogueContext(Set.of(), Map.of(DECISION, true, BANK, true), SWORD)).isEmpty());
        var noChoice = node.availableReplies(new DialogueContext(Set.of(FACT), Map.of(DECISION, true, TEND, true), SWORD));
        assertEquals(4, noChoice.size());
        assertFalse(noChoice.stream().anyMatch(reply -> reply.id().equals("ask-about-ashwick")));
        assertTrue(noChoice.stream().anyMatch(reply -> reply.id().equals("trust-choice")));
        var differentItem = Map.of(id("slot/weapon"), id("item/training-blade"));
        var noSword = node.availableReplies(new DialogueContext(Set.of(FACT), Map.of(DECISION, true, BANK, true), differentItem));
        assertEquals(4, noSword.size());
        assertFalse(noSword.stream().anyMatch(reply -> reply.id().equals("trust-choice")));
        assertTrue(noSword.stream().anyMatch(reply -> reply.id().equals("ask-about-ashwick")));

        var base = SaveSlots.newRun(91, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(base);
        run.discover(FACT);
        run.commitChoice(DECISION, BANK);
        var loaded = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.snapshot(base.player(), 10))));
        var context = new DialogueContext(loaded.discoveries(), loaded.worldFlags(), loaded.equipment());
        assertEquals(5, node.availableReplies(context).size());
        var other = new RunProgress(base);
        assertTrue(node.availableReplies(new DialogueContext(other.discoveries(), other.worldFlags(), other.equipment())).isEmpty());
    }

    @Test
    void missingRepliesHaveAnExitAndStaleRowsCannotRunEffects() {
        var catalog = ContentLoader.loadBundled();
        var fresh = SaveSlots.newRun(91, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(fresh);
        var noReplies = new DialogueConversation(catalog, NODE, run);
        assertEquals(List.of("Continue"), noReplies.page().replies());
        assertTrue(noReplies.confirm(0));
        assertEquals("Princess Elin", noReplies.page().speaker());
        assertEquals(List.of("End conversation"), noReplies.page().replies());
        assertFalse(noReplies.confirm(0));
        assertFalse(noReplies.confirm(0));

        run.discover(FACT);
        run.commitChoice(DECISION, BANK);
        var graph = new DialogueConversation(catalog, NODE, run);
        assertEquals(5, graph.page().replies().size());
        run.dialogueFlag(id("flag/asked-about-ashwick"), true);
        assertTrue(graph.confirm(0), "refresh stale list, do not advance or apply the old selection");
        assertEquals("Sir Rowan", graph.page().speaker());
        assertEquals(4, graph.page().replies().size());
        assertFalse(run.knowsFact(id("fact/elin-hearth-signal")));
    }
}

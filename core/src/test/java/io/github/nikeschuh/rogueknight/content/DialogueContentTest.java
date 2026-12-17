package io.github.nikeschuh.rogueknight.content;

import io.github.nikeschuh.rogueknight.dialogue.DialogueNode.Destination;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode.Effect;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode.EffectKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DialogueContentTest {
    private static final String NODE = """
        [{"type":"dialogue-speaker","id":"dev:rowan","name":"Rowan"},
         {"type":"dialogue-node","id":"dev:test","name":"Test node","speaker":"dev:rowan",
          "text":"Who goes there?","fallback":"end"}]
        """;

    @Test
    void bundledTwoSpeakerExchangeResolvesConditionalReplyAndFallback() {
        var catalog = ContentLoader.loadBundled();
        var opening = catalog.dialogueNode(rogue("dialogue/hearth-thread/ask")).orElseThrow();
        assertEquals("Sir Rowan", catalog.speaker(opening.speaker()).orElseThrow().name());
        assertTrue(opening.text().contains("thy thread"));
        var fact = rogue("fact/ashwick-brazier");
        var asked = rogue("flag/asked-about-ashwick");
        assertTrue(opening.availableReplies(ignored -> false, ignored -> false).isEmpty());

        var fallback = opening.fallbackIfNoReplies(ignored -> false, ignored -> false).orElseThrow();
        var elin = catalog.dialogueNode(fallback.next().orElseThrow()).orElseThrow();
        assertEquals("Princess Elin", catalog.speaker(elin.speaker()).orElseThrow().name());
        assertEquals(Destination.end(), elin.fallbackIfNoReplies(ignored -> false, ignored -> false).orElseThrow());
        assertEquals(List.of(new Effect(EffectKind.SET_FLAG, rogue("flag/elin-explained-thread"))), elin.effects());

        var replies = opening.availableReplies(Set.of(fact)::contains, ignored -> false);
        assertEquals(1, replies.size());
        var reply = replies.get(0);
        assertEquals("ask-about-ashwick", reply.id());
        assertEquals(List.of(new Effect(EffectKind.SET_FLAG, asked)), reply.effects());
        var followUp = catalog.dialogueNode(reply.target().next().orElseThrow()).orElseThrow();
        assertEquals(elin.speaker(), followUp.speaker());
        assertTrue(followUp.text().contains("Ashwick"));
        assertTrue(opening.fallbackIfNoReplies(Set.of(fact)::contains, ignored -> false).isEmpty());
        assertEquals(fallback, opening.fallbackIfNoReplies(Set.of(fact)::contains, Set.of(asked)::contains).orElseThrow());
    }

    @Test
    void requiresAnExplicitFallbackAndReportsBrokenSpeakerOrTarget() {
        rejects(NODE.replace(",\"fallback\":\"end\"", ""), "fallback", "non-empty string");
        rejects(NODE.replace("\"fallback\":\"end\"", "\"fallback\":\"dev:rowan\""), "fallback", "dev:rowan");
        rejects(NODE.replace("\"speaker\":\"dev:rowan\"", "\"speaker\":\"dev:missing\""), "speaker", "dev:missing");
    }

    @Test
    void rejectsDuplicateReplyIdsAndUnknownFactsInBothConditionsAndEffects() {
        var reply = "{\"id\":\"one\",\"text\":\"Hello\",\"target\":\"end\"}";
        rejects(NODE.replace("\"fallback\":", "\"replies\":[" + reply + "," + reply + "],\"fallback\":"), "duplicate reply");
        var missingFact = reply.replace("\"target\":", """
            "conditions":[{"kind":"fact_known","id":"dev:unknown"}],"target":""");
        rejects(NODE.replace("\"fallback\":", "\"replies\":[" + missingFact + "],\"fallback\":"), "conditions fact", "dev:unknown");
        rejects(NODE.replace("\"fallback\":", """
            "effects":[{"kind":"reveal_fact","id":"dev:unknown"}],"fallback":"""), "effects fact", "dev:unknown");
    }

    private static ContentId rogue(String id) { return new ContentId("rogueknight:" + id); }

    private static void rejects(String json, String... details) {
        var error = assertThrows(IllegalArgumentException.class,
            () -> ContentLoader.load(List.of(new ContentLoader.Source("exchange.json", json))));
        assertTrue(error.getMessage().contains("exchange.json record 'Test node'"), error::getMessage);
        for (String detail : details) assertTrue(error.getMessage().contains(detail), error::getMessage);
    }
}

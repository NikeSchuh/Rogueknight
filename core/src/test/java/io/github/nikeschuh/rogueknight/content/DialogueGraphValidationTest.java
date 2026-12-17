package io.github.nikeschuh.rogueknight.content;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DialogueGraphValidationTest {
    private static final String FILE = "dialogue/broken-loop.json";

    private String fixture() throws IOException {
        try (var stream = getClass().getResourceAsStream("/" + FILE)) {
            assertNotNull(stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private ContentCatalog load(String json) {
        return ContentLoader.load(List.of(new ContentLoader.Source(FILE, json)));
    }

    private IllegalArgumentException rejects(String json, String... fragments) {
        var failure = assertThrows(IllegalArgumentException.class, () -> load(json));
        assertTrue(failure.getMessage().contains(FILE), failure::getMessage);
        for (var fragment : fragments) assertTrue(failure.getMessage().contains(fragment), failure::getMessage);
        return failure;
    }

    @Test
    void rejectsFixtureWithNoExitThroughFallbackEvenThoughAConditionalReplyCanExit() throws IOException {
        rejects(fixture(), "Gate question", "fallback", "without a reachable exit",
            "test:dialogue/gate -> test:dialogue/wait -> test:dialogue/gate");
    }

    @Test
    void rejectsDeadCommittedReplyEvenWhenFallbackEnds() throws IOException {
        var json = fixture().replace("\"fallback\":\"test:dialogue/wait\"", "\"fallback\":\"end\"")
            .replace("\"target\":\"end\"", "\"target\":\"test:dialogue/wait\"");
        rejects(json, "Gate question", "reply path", "without a reachable exit");
    }

    @Test
    void acceptsRepairedGraphAndChecksBrokenLinks() throws IOException {
        var repaired = fixture().replace("\"fallback\":\"test:dialogue/gate\"", "\"fallback\":\"end\"");
        assertEquals(2, load(repaired).dialogueNodes().size());
        rejects(repaired.replace("\"target\":\"end\"", "\"target\":\"test:dialogue/missing\""),
            "Gate question", "reply 'show'.target", "test:dialogue/missing");
        rejects(repaired.replace("\"fallback\":\"test:dialogue/wait\"", "\"fallback\":\"test:dialogue/missing\""),
            "Gate question", "fallback", "test:dialogue/missing");
    }

    @Test
    void rejectsUndeclaredFlagsAndOutcomesAndContradictoryConditions() throws IOException {
        var repaired = fixture().replace("\"fallback\":\"test:dialogue/gate\"", "\"fallback\":\"end\"");
        rejects(repaired.replace("\"flag_set\",\"id\":\"test:flag/permit\"", "\"flag_set\",\"id\":\"test:flag/typo\""),
            "reply 'show'.conditions", "undeclared flag 'test:flag/typo'");
        rejects(repaired.replace("\"target\":\"end\"", "\"target\":\"end\",\"effects\":[{\"kind\":\"clear_flag\",\"id\":\"test:flag/typo\"}]"),
            "reply 'show'.effects", "undeclared flag 'test:flag/typo'");
        rejects(repaired.replace("\"flag_set\",\"id\":\"test:flag/permit\"", "\"decision_made\",\"id\":\"test:choice/gate/unknown\""),
            "undeclared choice outcome 'test:choice/gate/unknown'");
        rejects(repaired.replace("\"conditions\":[", "\"conditions\":[{\"kind\":\"flag_set\",\"id\":\"test:flag/permit\",\"expected\":false},"),
            "contradictory tests", "test:flag/permit");
    }
}

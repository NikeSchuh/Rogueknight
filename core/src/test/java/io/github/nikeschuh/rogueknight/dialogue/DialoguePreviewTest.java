package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.access.AccessOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DialoguePreviewTest {
    @TempDir Path temp;

    @Test
    void seededRunExploresEveryReplyAndUnseededRunUsesFallback() throws IOException {
        var out = new ByteArrayOutputStream();
        try (var report = new PrintStream(out, true, StandardCharsets.UTF_8)) {
            assertEquals(0, DialoguePreview.run(new String[]{}, report), out.toString());
            var fresh = out.toString(StandardCharsets.UTF_8);
            assertTrue(fresh.contains("Continue -> rogueknight:dialogue/hearth-thread/answer"));
            assertTrue(fresh.contains("2 states, 1 endings"));
            assertFalse(fresh.contains("banked the Ashwick embers"));

            out.reset();
            assertEquals(0, DialoguePreview.run(new String[]{
                "--fact=rogueknight:fact/ashwick-brazier",
                "--outcome=rogueknight:choice/ashwick-brazier/bank"
            }, report), out.toString());
            var seeded = out.toString(StandardCharsets.UTF_8);
            assertTrue(seeded.contains("I banked the Ashwick embers"));
            assertTrue(seeded.contains("6 states, 5 endings, 0 overflow"));
            assertTrue(seeded.contains(Math.round(100 * AccessOptions.maximumTextScale()) + "% text"));
        }
    }

    @Test
    void oversizedSpeakerLineAndReplyReportOverflowWithoutGraphics() throws IOException {
        var path = temp.resolve("oversize.json");
        try (var resource = getClass().getResourceAsStream("/dialogue/overflow-preview.json")) {
            assertNotNull(resource);
            Files.copy(resource, path);
        }
        var out = new ByteArrayOutputStream();
        try (var report = new PrintStream(out, true, StandardCharsets.UTF_8)) {
            assertEquals(1, DialoguePreview.run(new String[]{
                "--file=" + path, "--start=test:dialogue/overflow"
            }, report));
        }
        var text = out.toString(StandardCharsets.UTF_8);
        for (String part : new String[]{"speaker", "line", "reply 1"}) {
            assertTrue(text.contains("OVERFLOW test:dialogue/overflow " + part), text);
        }
    }
}

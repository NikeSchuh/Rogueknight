package io.github.nikeschuh.rogueknight.assets;

import io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator.AtlasBounds;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class SpriteMetadataValidatorTest {
    private static final String FRAMES = """
        [{"column":0,"durationMs":120,"anchors":{"clapper":[7,24]}},
         {"column":1,"durationMs":60,"anchors":{},"event":"clapper-sweep"},
         {"column":2,"durationMs":130,"anchors":{}}]
        """;
    private static final String CLIP = """
        {"version":1,"cellSize":32,"pivot":[16,28],"loop":false,
         "rows":{"south":%s,"west":%s,"north":%s}}
        """.formatted(FRAMES, FRAMES, FRAMES);
    private static final AtlasBounds VALID_BOUNDS = new AtlasBounds(4, 4, 96, 96, 128, 128, false);

    @Test
    void acceptsValidThreeFacingAttack() {
        assertTrue(SpriteMetadataValidator.validate(CLIP, VALID_BOUNDS, true).isEmpty());
    }

    @Test
    void rejectsMalformedClipWithNamedDiagnostics() {
        var malformed = CLIP.replace("[16,28]", "[33,28]")
            .replace("[7,24]", "[-1,24]")
            .replace("\"column\":2", "\"column\":3")
            .replace("\"column\":1,\"durationMs\":60,\"anchors\":{},\"event\":\"clapper-sweep\"", "\"column\":1,\"durationMs\":60,\"anchors\":{}")
            .replace("\"column\":0,\"durationMs\":120", "\"event\":\"clapper-sweep\",\"column\":0,\"durationMs\":120")
            .replace("\"north\"", "\"east\"");
        var errors = SpriteMetadataValidator.validate(malformed, VALID_BOUNDS, true);
        assertAll(
            () -> assertTrue(errors.stream().anyMatch(x -> x.startsWith("pivot")), errors::toString),
            () -> assertTrue(errors.stream().anyMatch(x -> x.startsWith("facing rows")), errors::toString),
            () -> assertTrue(errors.stream().anyMatch(x -> x.contains(".anchors.clapper")), errors::toString),
            () -> assertTrue(errors.stream().anyMatch(x -> x.contains(".column is outside")), errors::toString),
            () -> assertTrue(errors.stream().anyMatch(x -> x.contains("one event at index 1")), errors::toString)
        );
    }

    @Test
    void rejectsAnAtlasRegionThatExtendsBeyondThePage() {
        var clipped = new AtlasBounds(40, 4, 96, 96, 128, 128, false);
        assertTrue(SpriteMetadataValidator.validate(CLIP, clipped, true).contains("atlas region exceeds its page bounds"));
    }
}

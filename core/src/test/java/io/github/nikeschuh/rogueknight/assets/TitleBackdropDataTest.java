package io.github.nikeschuh.rogueknight.assets;

import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TitleBackdropDataTest {
    private static final String JSON = """
        {"image":"hearth.png","width":480,"height":270,
         "flame":{"x":14,"y":160,"width":46,"height":40,"frames":[
         {"file":"flame-0.png","durationMs":180},{"file":"flame-1.png","durationMs":220}]}}
        """;

    @Test
    void variableFrameTimesWrapCleanlyAndBoundsAreValidated() {
        var data = TitleBackdropData.parse("test", JSON);
        assertEquals(0, data.flame().frameAt(179));
        assertEquals(1, data.flame().frameAt(180));
        assertEquals(1, data.flame().frameAt(399));
        assertEquals(0, data.flame().frameAt(400));
        assertEquals(new TitleBackdropData.Layout(0, 0, 2), data.fit(960, 540));
        assertEquals(new TitleBackdropData.Layout(160, 0, 2), data.fit(1280, 540));
        assertThrows(IllegalArgumentException.class, () -> TitleBackdropData.parse("test", JSON.replace("160", "241")));
        assertThrows(IllegalArgumentException.class, () -> TitleBackdropData.parse("test", JSON.replace("180", "0")));
    }

    @Test
    void shippedArtMatchesMetadataAndFlameFramesActuallyDiffer() throws IOException {
        TitleBackdropData data;
        try (var stream = getClass().getResourceAsStream("/title/hearth.json")) {
            assertNotNull(stream, "shipped title metadata");
            data = TitleBackdropData.parse("hearth.json", new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
        try (var stream = getClass().getResourceAsStream("/title/" + data.image())) {
            assertNotNull(stream);
            var image = ImageIO.read(stream);
            assertEquals(data.width(), image.getWidth());
            assertEquals(data.height(), image.getHeight());
        }
        var signatures = new java.util.HashSet<Integer>();
        for (var frame : data.flame().frames()) {
            try (var stream = getClass().getResourceAsStream("/title/" + frame.file())) {
                assertNotNull(stream, frame.file());
                var image = ImageIO.read(stream);
                assertTrue(image.getColorModel().hasAlpha());
                assertEquals(data.flame().width(), image.getWidth());
                assertEquals(data.flame().height(), image.getHeight());
                int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
                assertTrue(java.util.Arrays.stream(pixels).anyMatch(p -> (p >>> 24) == 0));
                assertTrue(java.util.Arrays.stream(pixels).anyMatch(p -> (p >>> 24) > 0));
                signatures.add(java.util.Arrays.hashCode(pixels));
            }
        }
        assertTrue(signatures.size() > 1, "The flame must animate");
    }
}

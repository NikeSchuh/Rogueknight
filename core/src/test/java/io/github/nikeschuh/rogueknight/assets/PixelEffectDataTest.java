package io.github.nikeschuh.rogueknight.assets;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PixelEffectDataTest {
    @Test void returnedLoopsHaveRealAlphaDistinctFramesAndExactBoundaries() throws Exception {
        for (var kind : PixelEffects.Kind.values()) {
            String stem = kind.stem();
            try (var png = getClass().getResourceAsStream("/" + stem + ".png");
                 var json = getClass().getResourceAsStream("/" + stem + ".json")) {
                assertNotNull(png, stem);
                assertNotNull(json, stem);
                var sheet = ImageIO.read(png);
                assertTrue(sheet.getColorModel().hasAlpha(), stem);
                var data = PixelEffectData.parse(stem, new String(json.readAllBytes(), StandardCharsets.UTF_8),
                    sheet.getWidth(), sheet.getHeight());
                assertEquals(6, data.frames().size(), stem);
                var unique = new java.util.HashSet<Integer>();
                int at = 0;
                for (var frame : data.frames()) {
                    int[] px = sheet.getRGB(frame.column() * 16, 0, 16, 16, null, 0, 16);
                    assertTrue(java.util.Arrays.stream(px).anyMatch(p -> (p >>> 24) == 0), stem);
                    unique.add(java.util.Arrays.hashCode(px));
                    assertEquals(frame.column(), data.columnAt(at, true), stem);
                    at += frame.durationMs();
                }
                assertEquals(6, unique.size(), stem);
                assertEquals(0, data.columnAt(at, true), stem);
                assertEquals(-1, data.columnAt(at, false), stem);
            }
        }
    }
}

package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class HudFontDataTest {
    @TempDir Path temp;

    @Test
    void smallestBitmapHasReadableCapHeightAndValidGlyphsForTheHud() throws Exception {
        checkFont("hud-small", 16, 11, "[E] Enter courtyard [H] HEALING FLASK");
        checkFont("hud-value", 20, 14, "100 / 100 3 / 3");
    }

    private void checkFont(String name, int nominalSize, int minCapitalPixels, String sample) throws Exception {
        var loader = getClass().getClassLoader();
        Path metadata = temp.resolve(name + ".fnt");
        try (var source = loader.getResourceAsStream("ui/" + name + ".fnt")) {
            assertNotNull(source);
            Files.copy(source, metadata);
        }
        var metrics = new BitmapFontData(new FileHandle(metadata.toFile()), false);
        assertTrue(Files.readString(metadata).contains("size=" + nominalSize + " "));
        assertTrue(metrics.getGlyph('H').height >= minCapitalPixels);
        try (var source = loader.getResourceAsStream("ui/" + name + ".png")) {
            assertNotNull(source);
            var image = ImageIO.read(source);
            for (char c : sample.toCharArray()) {
                var glyph = metrics.getGlyph(c);
                assertNotNull(glyph, () -> "missing glyph: " + c);
                assertTrue(glyph.xadvance > 0);
                assertTrue(glyph.srcX + glyph.width <= image.getWidth());
                assertTrue(glyph.srcY + glyph.height <= image.getHeight());
                if (c != ' ') {
                    boolean visible = false;
                    for (int y = glyph.srcY; y < glyph.srcY + glyph.height; y++)
                        for (int x = glyph.srcX; x < glyph.srcX + glyph.width; x++)
                            visible |= (image.getRGB(x, y) >>> 24) > 160;
                    assertTrue(visible, () -> "blank glyph: " + c);
                }
            }
        }
    }
}

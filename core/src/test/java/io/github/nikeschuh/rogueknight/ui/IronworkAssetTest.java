package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.utils.JsonReader;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.InputStream;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class IronworkAssetTest {
    @Test
    void exactDimensionsAlphaAndPositiveStretchCentersMatchTheKitContract() throws Exception {
        try (var json = asset("hud-kit.json")) {
            var spec = new JsonReader().parse(json);
            assertEquals("nearest", spec.getString("filter"));
            var entries = spec.get("assets");
            var expected = Set.of("portrait-bezel", "portrait", "resource-frame", "ability-socket",
                "tooltip", "sword", "dodge", "flask");
            assertEquals(expected.size(), entries.size);
            for (String name : expected) {
                try (var source = asset(name + ".png")) {
                    var image = ImageIO.read(source);
                    var entry = entries.get(name);
                    assertEquals(entry.getInt("width"), image.getWidth());
                    assertEquals(entry.getInt("height"), image.getHeight());
                    assertTrue(image.getColorModel().hasAlpha());
                    if (entry.has("splits")) {
                        var split = entry.get("splits");
                        assertTrue(split.getInt("left") + split.getInt("right") < image.getWidth());
                        assertTrue(split.getInt("top") + split.getInt("bottom") < image.getHeight());
                        assertEquals(255, image.getRGB(image.getWidth() / 2, image.getHeight() / 2) >>> 24);
                    }
                    if (name.equals("portrait-bezel")) assertEquals(0, image.getRGB(24, 24) >>> 24);
                }
            }
        }
    }

    private InputStream asset(String name) {
        var input = getClass().getClassLoader().getResourceAsStream("ui/ironwork/" + name);
        assertNotNull(input, name);
        return input;
    }
}

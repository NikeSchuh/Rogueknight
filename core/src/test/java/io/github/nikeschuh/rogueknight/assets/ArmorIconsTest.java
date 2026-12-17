package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.utils.JsonReader;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ArmorIconsTest {
    @Test void allEightNativeIconsHaveMatchingInventoryIdsAndTransparentMargins() throws Exception {
        try (var source = getClass().getResourceAsStream("/ui/armor/icons.json")) {
            assertNotNull(source);
            var manifest = new JsonReader().parse(new InputStreamReader(source, StandardCharsets.UTF_8));
            var anchor = manifest.get("centerAnchorPx");
            assertEquals(8, anchor.getInt(0));
            assertEquals(8, anchor.getInt(1));
            assertEquals("nearest", manifest.getString("filter"));
            assertFalse(manifest.getBoolean("mipmaps"));
            var keys = new HashSet<String>();
            for (var entry : manifest.get("icons")) {
                var material = ArmorIcons.Material.valueOf(entry.getString("material").toUpperCase(Locale.ROOT));
                var part = ArmorIcons.Part.valueOf(entry.getString("part").toUpperCase(Locale.ROOT));
                var slot = ItemProperties.Slot.valueOf(entry.getString("slot"));
                var key = ArmorIcons.key(material, part);
                assertTrue(keys.add(key), key);
                assertEquals("art.ui.armor." + entry.getString("material") + "." + entry.getString("part"),
                    entry.getString("id"));
                assertEquals("ui/" + key + ".png", entry.getString("path"));
                var item = new ItemInstance(new UUID(0, keys.size()), ArmorIcons.templateId(material, part),
                    new ItemProperties("Fixture armor", ItemProperties.Rarity.COMMON, 1, slot,
                        Map.of(), Optional.empty()));
                assertEquals(key, ArmorIcons.forItem(item));
                try (var png = getClass().getResourceAsStream("/" + entry.getString("path"))) {
                    assertNotNull(png);
                    var image = ImageIO.read(png);
                    assertEquals(16, image.getWidth());
                    assertEquals(16, image.getHeight());
                    int opaque = 0;
                    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                        int alpha = image.getRGB(x,y) >>> 24;
                        if (alpha > 0) opaque++;
                        if (y == 0 || y == 15 || x == 0 || x == 15) assertEquals(0, alpha, key);
                    }
                    assertTrue(opaque >= 36 && opaque < 200, key);
                }
            }
            assertEquals(8, keys.size());
        }
    }
}

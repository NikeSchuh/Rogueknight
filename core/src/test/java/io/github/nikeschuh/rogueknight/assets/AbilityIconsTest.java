package io.github.nikeschuh.rogueknight.assets;

import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.BitSet;
import static org.junit.jupiter.api.Assertions.*;

class AbilityIconsTest {
    @Test void sixNativeIconsHaveTransparentPaddingAndDistinctSilhouettes() throws Exception {
        var shapes = new ArrayList<BitSet>();
        for (var ability : Ability.values()) {
            if (ability == Ability.EMPTY) continue;
            try (var stream = getClass().getResourceAsStream("/" + AbilityIcons.path(ability))) {
                assertNotNull(stream, ability.label());
                var image = ImageIO.read(stream);
                assertEquals(16, image.getWidth());
                assertEquals(16, image.getHeight());
                assertTrue(image.getColorModel().hasAlpha());
                var mask = new BitSet(256);
                int bright = 0;
                for (int y=0;y<16;y++) for (int x=0;x<16;x++) {
                    int rgba = image.getRGB(x,y);
                    if (rgba >>> 24 == 255) {
                        mask.set(y*16+x);
                        int red = rgba >> 16 & 255, green = rgba >> 8 & 255, blue = rgba & 255;
                        if ((red*21 + green*72 + blue*7)/100 >= 105) bright++;
                    }
                }
                assertTrue(mask.cardinality() >= 40 && mask.cardinality() <= 150, ability.label());
                assertTrue(bright >= 14, ability.label());
                for (var previous : shapes) {
                    var distance = (BitSet) mask.clone(); distance.xor(previous);
                    assertTrue(distance.cardinality() >= 35, ability.label());
                }
                shapes.add(mask);
            }
        }
        assertEquals(6, shapes.size());
    }
}

package io.github.nikeschuh.rogueknight.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ResourceStripTest {
    @Test
    void fillClampsAndUsesWholePixels() {
        assertEquals(0, ResourceStrip.fillWidth(84, 0, 100));
        assertEquals(0, ResourceStrip.fillWidth(84, 40, 0));
        assertEquals(63, ResourceStrip.fillWidth(84, 75, 100));
        assertEquals(27, ResourceStrip.fillWidth(84, 33, 100));
        assertEquals(84, ResourceStrip.fillWidth(84, 150, 100));
    }
}

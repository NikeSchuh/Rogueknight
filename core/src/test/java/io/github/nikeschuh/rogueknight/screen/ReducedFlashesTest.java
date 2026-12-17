package io.github.nikeschuh.rogueknight.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReducedFlashesTest {
    @Test
    void reducedModeKeepsVisibleFootprintButRemovesTheImpactBrightnessJump() {
        assertTrue(GroundWarningRenderer.warningOpacity(1, false, true) >= .30f);
        assertEquals(GroundWarningRenderer.warningOpacity(0, false, true),
            GroundWarningRenderer.warningOpacity(0, true, true), .00001);
        assertTrue(GroundWarningRenderer.warningOpacity(0, true, false)
            > GroundWarningRenderer.warningOpacity(0, true, true));
    }
}

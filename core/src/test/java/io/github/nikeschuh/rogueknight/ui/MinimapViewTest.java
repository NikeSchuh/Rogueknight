package io.github.nikeschuh.rogueknight.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class MinimapViewTest {
    @Test
    void cornerPanelClearsTheQuestRibbonAndTrainingReadoutAtMinimumSize() {
        var compact = MinimapView.layout(640, 420);
        assertEquals(18, 640 - compact.x() - compact.width());
        assertTrue(compact.y() + compact.height() < 420 - 97);
        assertTrue(compact.y() >= 420 - 108 - MinimapView.TRAINING_HUD_SHIFT);
        assertTrue(420 - 256 - MinimapView.TRAINING_HUD_SHIFT >= 54, "training HUD clears the quickbar");
        assertEquals(18, 1280 - MinimapView.layout(1280, 720).x() - 134);
    }

    @Test
    void smallMapsCenterAndLargeMapsPanWithoutLeavingRoomBounds() {
        var frame = MinimapView.layout(1280, 720);
        var small = MinimapView.project(frame, 320, 192, 16, 2);
        assertEquals((frame.left() + frame.contentWidth() / 2), small.x(160));
        assertEquals((frame.bottom() + frame.contentHeight() / 2), small.y(96));
        var edge = MinimapView.project(frame, 3200, 2400, 3199, 2399);
        assertEquals(3200, edge.worldRight(), .001);
        assertEquals(2400, edge.worldTop(), .001);
        var center = MinimapView.project(frame, 3200, 2400, 1600, 1200);
        assertEquals((frame.left() + frame.contentWidth() / 2), center.x(1600));
        assertEquals((frame.bottom() + frame.contentHeight() / 2), center.y(1200));
    }
}

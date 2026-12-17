package io.github.nikeschuh.rogueknight.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class WorldViewportTest {
    @Test
    void mouseProjectionUsesResizedBarsAndSnappedCamera() {
        var view = new WorldViewport();
        view.follow(24.6, -7.2);
        view.resize(1280, 720);
        assertEquals(new WorldViewport.Bounds(0, 0, 1280, 720), view.bounds());
        assertEquals(new WorldViewport.Point(89, 25), view.unproject(768, 296).orElseThrow());

        view.resize(1000, 700);
        assertEquals(new WorldViewport.Bounds(180, 170, 640, 360), view.bounds());
        assertEquals(new WorldViewport.Point(89, 25), view.unproject(564, 318).orElseThrow());
        assertEquals(new WorldViewport.Point(25, -7), view.unproject(500, 350).orElseThrow());
        assertTrue(view.unproject(179, 350).isEmpty());
        assertTrue(view.unproject(820, 350).isEmpty());
        assertTrue(view.unproject(500, 169).isEmpty());
        assertTrue(view.unproject(500, 530).isEmpty());
    }

    @Test
    void smallWindowPreservesAspectAndRejectsAnEmptyViewport() {
        var view = new WorldViewport();
        view.resize(320, 320);
        assertEquals(new WorldViewport.Bounds(0, 70, 320, 180), view.bounds());
        assertEquals(new WorldViewport.Point(64, 32), view.unproject(192, 144).orElseThrow());
        view.resize(0, 0);
        assertTrue(view.unproject(0, 0).isEmpty());
    }
    @Test
    void highDpiUsesWholeDevicePixelsAndLogicalPointerCoordinates() {
        var view = new WorldViewport();
        view.follow(25, -7);
        view.resize(960, 540, 1920, 1080);
        assertEquals(new WorldViewport.Bounds(0, 0, 1920, 1080), view.bounds());
        assertEquals(new WorldViewport.Point(480, 270), view.project(25, -7).orElseThrow());
        assertEquals(new WorldViewport.Point(25, -7), view.unproject(480, 270).orElseThrow());

        view.resize(801, 563, 1202, 845);
        assertEquals(new WorldViewport.Bounds(281, 242, 640, 360), view.bounds());
        var logical = view.project(89, 25).orElseThrow();
        var roundTrip = view.unproject(logical.x(), 563 - logical.y()).orElseThrow();
        assertEquals(89, roundTrip.x(), 1e-9);
        assertEquals(25, roundTrip.y(), 1e-9);
        assertTrue(view.unproject(0, 280).isEmpty());
    }
}

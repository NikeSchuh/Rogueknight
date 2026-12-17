package io.github.nikeschuh.rogueknight.display;

import io.github.nikeschuh.rogueknight.display.DisplayOptions.Mode;
import io.github.nikeschuh.rogueknight.screen.WorldViewport;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DisplayOptionsTest {
    private static final Mode WINDOW = new Mode(false, 960, 540);
    private static final Mode LARGE_WINDOW = new Mode(false, 1280, 720);
    private static final Mode FULL = new Mode(true, 1440, 900);

    @Test
    void timesOutExactlyAtTheDeadlineAndNeverPersistsAnUnconfirmedPreview() {
        var clock = new AtomicLong();
        var backend = new DisplayFixture();
        var persisted = new ArrayList<Mode>();
        var options = new DisplayOptions(backend, clock::get, persisted::add);
        options.cycleResolution(1);
        assertEquals(LARGE_WINDOW, options.draft());
        assertTrue(options.preview());
        assertEquals(LARGE_WINDOW, backend.current());
        clock.set(9_999_999_999L);
        assertFalse(options.tick());
        assertEquals(1, options.secondsLeft());
        clock.incrementAndGet();
        assertTrue(options.tick());
        assertEquals(WINDOW, backend.current());
        assertEquals(WINDOW, options.draft());
        assertFalse(options.confirm());
        assertTrue(persisted.isEmpty());
    }

    @Test
    void confirmationPersistsTheAcceptedFullscreenAndViewportReprojectsBothDirections() {
        var backend = new DisplayFixture();
        var stored = new ArrayList<Mode>();
        var options = new DisplayOptions(backend, () -> 300, stored::add);
        var viewport = new WorldViewport();
        viewport.follow(224, 64);
        options.toggleFullscreen();
        assertTrue(options.preview());
        assertTrue(options.confirm());
        assertEquals(List.of(FULL), stored);
        viewport.resize(backend.current().width(), backend.current().height());
        assertEquals(new WorldViewport.Bounds(80, 90, 1280, 720), viewport.bounds());
        assertEquals(new WorldViewport.Point(244, 74), viewport.unproject(760, 430).orElseThrow());
        assertTrue(viewport.unproject(79, 430).isEmpty());

        options.toggleFullscreen();
        assertTrue(options.preview());
        viewport.resize(backend.current().width(), backend.current().height());
        assertEquals(new WorldViewport.Point(244, 74), viewport.unproject(680, 340).orElseThrow());
        options.revert();
        assertEquals(FULL, backend.current());
        assertEquals(List.of(FULL), stored);
    }

    private static final class DisplayFixture implements DisplayOptions.Backend {
        private Mode actual = WINDOW;
        public Mode current() { return actual; }
        public List<Mode> modes(boolean full) { return full ? List.of(FULL) : List.of(WINDOW, LARGE_WINDOW); }
        public boolean apply(Mode mode) { actual = mode; return true; }
    }
}

package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ScreenAdapter;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ScreenRouterTest {
    @Test
    void routesBootTitleAndPlayTwiceAndDisposesEveryVisitExactlyOnce() {
        var visits = new ArrayList<Probe>();
        var liveResources = new ArrayList<Object>();
        var router = new ScreenRouter(route -> {
            assertTrue(liveResources.isEmpty(), "Previous screen must already be disposed");
            var probe = new Probe(route, liveResources);
            visits.add(probe);
            return probe;
        });
        var sequence = List.of(Route.BOOT, Route.TITLE, Route.PLAY, Route.BOOT, Route.TITLE, Route.PLAY);

        router.resize(960, 540);
        for (var route : sequence) {
            router.goTo(route);
            router.goTo(route); // Selecting the active route is a no-op.
            assertEquals(route, router.route());
            assertEquals(1, liveResources.size());
            router.render(1f / 60f);
        }

        router.close();
        router.close();
        assertNull(router.route());
        assertTrue(liveResources.isEmpty());
        assertEquals(sequence, visits.stream().map(probe -> probe.route).toList());
        for (var visit : visits) {
            assertEquals(List.of("show", "resize", "render", "hide", "dispose"), visit.calls);
        }
    }

    private static final class Probe extends ScreenAdapter {
        private final Route route;
        private final List<Object> liveResources;
        private final List<String> calls = new ArrayList<>();
        private final Object resource = new Object();

        private Probe(Route route, List<Object> liveResources) {
            this.route = route;
            this.liveResources = liveResources;
        }

        @Override public void show() {
            liveResources.add(resource);
            calls.add("show");
        }

        @Override public void resize(int width, int height) {
            assertEquals(960, width);
            assertEquals(540, height);
            calls.add("resize");
        }

        @Override public void render(float delta) {
            assertTrue(liveResources.contains(resource));
            calls.add("render");
        }

        @Override public void hide() {
            assertTrue(liveResources.contains(resource));
            calls.add("hide");
        }

        @Override public void dispose() {
            assertTrue(liveResources.remove(resource));
            calls.add("dispose");
        }
    }
}

package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.world.SceneDepth.Anchor;
import io.github.nikeschuh.rogueknight.world.SceneDepth.Bounds;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class SceneDepthTest {
    @Test
    void sortsTwoActorsAndPropsByTheirFeetWithStableTies() {
        var north = new Anchor("rowan", 40, true);
        var arch = new Anchor("arch", 32, false);
        var tie = new Anchor("bellguard", 32, true);
        var south = new Anchor("pillar", 20, false);
        var items = new ArrayList<>(List.of(south, tie, north, arch));
        items.sort(SceneDepth.BACK_TO_FRONT);
        assertEquals(List.of(north, arch, tie, south), items);
    }

    @Test
    void fadesOnlyOnTheOverlappingSideBehindTheArch() {
        var arch = new Anchor("arch", 32, false);
        var pixels = new Bounds(192, 32, 64, 16);
        assertEquals(SceneDepth.FADED_ALPHA, SceneDepth.targetAlpha(arch, pixels, true,
            new Anchor("rowan", 40, true), new Bounds(216, 35, 16, 16)));
        assertEquals(1f, SceneDepth.targetAlpha(arch, pixels, true,
            new Anchor("rowan", 27, true), new Bounds(216, 22, 16, 16)));
        assertEquals(1f, SceneDepth.targetAlpha(arch, pixels, true,
            new Anchor("rowan", 40, true), new Bounds(120, 35, 16, 16)));
    }

    @Test
    void fadeInterpolatesAndReturnsWithoutOvershooting() {
        float halfway = SceneDepth.fade(1f, SceneDepth.FADED_ALPHA, 0.0625f);
        assertEquals(0.65f, halfway, 1e-6f);
        assertEquals(SceneDepth.FADED_ALPHA, SceneDepth.fade(halfway, SceneDepth.FADED_ALPHA, 1f));
        assertEquals(1f, SceneDepth.fade(SceneDepth.FADED_ALPHA, 1f, 1f));
    }
}

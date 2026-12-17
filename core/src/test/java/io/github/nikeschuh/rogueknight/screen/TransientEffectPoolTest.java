package io.github.nikeschuh.rogueknight.screen;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class TransientEffectPoolTest {
    @Test void overflowAndExpiryReuseTheOriginalSlots() {
        var pool = new TransientEffectPool(2);
        pool.add(10, 11, 0);
        pool.add(20, 21, 1);
        var first = pool.at(0);
        var second = pool.at(1);

        pool.add(30, 31, 2);
        assertEquals(2, pool.size());
        assertSame(second, pool.at(0));
        assertSame(first, pool.at(1));
        assertEquals(30, first.x);

        pool.expire(4, 3);
        assertEquals(1, pool.size());
        assertSame(first, pool.at(0));
        pool.expire(5, 3);
        assertEquals(0, pool.size());
        pool.add(40, 41, 5);
        assertSame(first, pool.at(0));
    }

    @Test void castStormCannotSpendDustOrHostileWarningCapacity() {
        var decorations = new WorldDecorations();
        var point = new Point(105.5, 105.5);
        var warning = new GroundWarningRenderer(new GroundFootprint.Circle(point, 11.5), point);
        var cue = warning.cueBounds();
        decorations.footfall(105, 105, 10);
        for (int i = 0; i < 10_000; i++) decorations.castBurst(105, 105, 10);
        assertEquals(WorldDecorations.MAX_CASTS, decorations.castCount());
        assertEquals(1, decorations.dustCount());
        assertEquals(cue, warning.cueBounds());
        decorations.expire(39, 670, 495);
        assertEquals(WorldDecorations.MAX_CASTS, decorations.castCount());
        decorations.expire(40, 670, 495);
        assertEquals(0, decorations.castCount());
        assertEquals(1, decorations.dustCount());
        decorations.clear();
        assertEquals(0, decorations.dustCount());
        assertEquals(cue, warning.cueBounds());
    }

    @Test void hitFeedbackStillCoalescesRefreshesAndExpires() {
        var pool = new TransientEffectPool(2);
        pool.addHit(5, 1, 2, 0, 10);
        pool.addHit(8, 3, 4, 1, 4);
        pool.addHit(5, 2, 5, 7, 3);
        assertEquals(13, pool.find(5).amount);
        assertEquals(5, pool.at(1).key);
        pool.addHit(5, 2, 5, 15, 2);
        assertEquals(2, pool.find(5).amount);
        pool.addHit(5, 2, 5, 16, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, pool.find(5).amount);
        pool.addHit(9, 0, 2, 16, 5);
        assertNull(pool.find(8));

        var feedback = new HitFeedback();
        for (int i = 0; i < 100; i++) feedback.add(i, new Point(i, i), 1, 21);
        assertEquals(HitFeedback.MAX_TARGETS, feedback.activeCount());
        assertFalse(feedback.flashes(0, 21));
        assertTrue(feedback.flashes(99, 25));
        assertFalse(feedback.flashes(99, 26));
        feedback.step(51);
        assertEquals(0, feedback.activeCount());
    }
}

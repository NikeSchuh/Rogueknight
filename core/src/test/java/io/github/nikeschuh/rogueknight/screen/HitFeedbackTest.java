package io.github.nikeschuh.rogueknight.screen;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class HitFeedbackTest {
    @Test
    void overlappingDamageLabelsYieldToCountdownAndEachOther() {
        var viewport = new Bounds(0, 0, 120, 100);
        var cue = new Bounds(65, 50, 34, 5);
        var first = HitFeedback.place(50, 50, 12, 9, List.of(cue), viewport);
        assertNotNull(first);
        assertFalse(first.overlaps(cue));
        var second = HitFeedback.place(50, 50, 12, 9, List.of(cue, first), viewport);
        assertNotNull(second);
        assertFalse(second.overlaps(cue));
        assertFalse(second.overlaps(first));
        assertNull(HitFeedback.place(50, 50, 12, 9, List.of(viewport), viewport));
    }

    @Test
    void flashIsBriefAndZeroDamageDoesNotStartIt() {
        var feedback = new HitFeedback();
        var pos = new Point(50, 50);
        feedback.add(1, pos, 0, 11);
        assertFalse(feedback.flashes(1, 11));
        feedback.add(1, pos, 8, 11);
        feedback.add(2, pos, 7, 11);
        assertTrue(feedback.flashes(1, 15));
        assertTrue(feedback.flashes(2, 15));
        assertFalse(feedback.flashes(1, 16));
    }
}

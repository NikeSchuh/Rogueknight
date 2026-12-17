package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.animation.AnimationClip.Frame;
import io.github.nikeschuh.rogueknight.animation.ClipPlayer.FrameEvent;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ClipPlayerTest {
    @Test
    void strikeFiresOnceEvenWhenCatchUpSkipsDrawingTheStrikeFrame() {
        var player = new ClipPlayer(new AnimationClip(
            List.of(new Frame(20), new Frame(20, "strike"), new Frame(60)), false));
        var clock = new FixedStepClock();
        var events = new ArrayList<FrameEvent>();
        var drawnFrames = new ArrayList<Integer>();
        Runnable tick = () -> events.addAll(player.advanceTicks(1));

        drawnFrames.add(player.frameIndex());
        assertEquals(4, clock.advance(70_000_000, tick));
        drawnFrames.add(player.frameIndex());
        assertEquals(List.of(0, 2), drawnFrames);
        assertEquals(List.of(new FrameEvent(1, "strike")), events);
        assertFalse(player.complete());
        assertEquals(2, clock.advance(30_000_000, tick));
        assertTrue(player.complete());
        assertEquals(2, player.frameIndex());
        clock.advance(80_000_000, tick);
        assertEquals(List.of(new FrameEvent(1, "strike")), events);
    }

    @Test
    void loopingEmitsEveryEntryInOrderIncludingWrapsAndExactBoundaries() {
        var player = new ClipPlayer(new AnimationClip(
            List.of(new Frame(20, "start"), new Frame(30, "second")), true));
        assertEquals(List.of(), player.advanceMillis(0));
        assertEquals(List.of(new FrameEvent(0, "start"), new FrameEvent(1, "second"),
            new FrameEvent(0, "start"), new FrameEvent(1, "second"),
            new FrameEvent(0, "start")), player.advanceMillis(100));
        assertEquals(0, player.frameIndex());
        assertEquals(List.of(), player.advanceMillis(19));
        assertEquals(List.of(new FrameEvent(1, "second")), player.advanceMillis(1));
        assertEquals(1, player.frameIndex());
        assertFalse(player.complete());
    }

    @Test
    void oneFrameOneShotHoldsUntilExactEndAndNeverRefires() {
        var player = new ClipPlayer(new AnimationClip(List.of(new Frame(50, "begin")), false));
        assertEquals(List.of(new FrameEvent(0, "begin")), player.advanceTicks(2));
        assertFalse(player.complete());
        assertEquals(List.of(), player.advanceTicks(1));
        assertTrue(player.complete());
        assertEquals(0, player.frameIndex());
        assertEquals(List.of(), player.advanceMillis(100));
        assertThrows(IllegalArgumentException.class, () -> player.advanceTicks(-1));
    }

    @Test
    void rejectsInvalidClipsAndSnapshotsAuthoredFrames() {
        assertThrows(IllegalArgumentException.class, () -> new AnimationClip(List.of(), true));
        assertThrows(IllegalArgumentException.class, () -> new Frame(0));
        assertThrows(IllegalArgumentException.class, () -> new Frame(10, " "));
        var frames = new ArrayList<>(List.of(new Frame(10)));
        var clip = new AnimationClip(frames, false);
        frames.clear();
        assertEquals(List.of(new Frame(10)), clip.frames());
    }
}

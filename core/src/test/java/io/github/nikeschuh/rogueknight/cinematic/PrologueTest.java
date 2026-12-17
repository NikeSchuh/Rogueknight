package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.world.RoomMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class PrologueTest {
    @Test void finalFrameMatchesPlayableAnchorAndInvalidRegistrationIsRejected() throws Exception {
        var scene = Prologue.read();
        assertDoesNotThrow(() -> Prologue.validateBedside(scene, 192, new RoomMap.Spawn(120, 60)));
        assertThrows(IllegalArgumentException.class,
            () -> Prologue.validateBedside(scene, 192, new RoomMap.Spawn(120, 59)));
    }

    @Test void naturalAndSkippedNightmareCommitSameEndingWithoutReplayingAudio() throws Exception {
        var scene = Prologue.read();
        var natural = new CutscenePlayer(scene);
        var naturalCues = new ArrayList<Integer>();
        natural.advance(scene.durationTicks(), cue -> naturalCues.add(cue.tick()));
        var naturalEnds = new ArrayList<CutsceneEndState>();
        assertTrue(natural.commitEndState(naturalEnds::add));
        assertFalse(natural.commitEndState(naturalEnds::add));
        assertEquals(List.of(58, 326, 474), naturalCues);

        var skipped = new CutscenePlayer(scene);
        var skipCues = new ArrayList<Integer>();
        skipped.advance(70, cue -> skipCues.add(cue.tick()));
        skipped.skip();
        skipped.advance(660, cue -> skipCues.add(cue.tick()));
        var skippedEnds = new ArrayList<CutsceneEndState>();
        assertTrue(skipped.commitEndState(skippedEnds::add));
        assertFalse(skipped.commitEndState(skippedEnds::add));
        assertEquals(List.of(58), skipCues);
        assertEquals(naturalEnds, skippedEnds);
        assertEquals(natural.view(), skipped.view());
    }
}

package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CutsceneControlTest {
    @TempDir Path temp;

    private static CutsceneTimeline fixture() throws Exception {
        try (var source = new InputStreamReader(CutsceneControlTest.class.getResourceAsStream("/cinematics/hearth-fixture.json"),
            StandardCharsets.UTF_8)) {
            return CutsceneLoader.read(source, "hearth-fixture.json");
        }
    }

    @Test void pauseAndResumePreserveFrameAndDoNotReplayAudio() throws Exception {
        var player = new CutscenePlayer(fixture());
        var heard = new ArrayList<Integer>();
        player.setPaused(true);
        player.advance(60, cue -> fail("Paused at tick zero"));
        assertEquals(0, player.tick());
        player.setPaused(false);
        player.advance(116, cue -> heard.add(cue.tick()));
        player.setPaused(true);
        player.advance(200, cue -> fail("Paused near audio cue"));
        assertEquals(116, player.tick());
        player.setPaused(false);
        player.advance(2, cue -> heard.add(cue.tick()));
        player.advance(0, cue -> fail("Replayed boundary cue"));
        assertEquals(List.of(0, 118), heard);
    }

    @Test void advanceUsesAuthoredBeatAndDropsOnlyTheJumpedAudio() throws Exception {
        var player = new CutscenePlayer(fixture());
        var heard = new ArrayList<Integer>();
        var endings = new ArrayList<CutsceneEndState>();
        player.start(cue -> heard.add(cue.tick()));
        player.setPaused(true);
        player.advanceBeat();
        assertTrue(player.paused());
        assertEquals(150, player.tick());
        assertTrue(player.view().caption().text().startsWith("Yet the"));
        assertFalse(player.commitEndState(endings::add));
        player.setPaused(false);
        player.advance(72, cue -> heard.add(cue.tick()));
        assertEquals(List.of(0, 222), heard);
        player.advanceBeat();
        assertTrue(player.finished());
        assertTrue(player.commitEndState(endings::add));
        assertEquals(1, endings.size());
        assertFalse(player.commitEndState(endings::add));
    }

    @Test void skippingBeforeAndAfterFinalStoryCueUsesNaturalOutcomeWithoutAudioReplay() throws Exception {
        var timeline = fixture();
        var finished = new ArrayList<CutsceneEndState>();
        for (int stop : List.of(0, 281, 282, 300)) {
            var player = new CutscenePlayer(timeline);
            var heard = new ArrayList<Integer>();
            if (stop > 0) player.advance(stop, cue -> heard.add(cue.tick()));
            assertEquals(stop >= 282, player.reachedStoryCue());
            assertEquals(stop == 300, player.finished());
            if (!player.finished()) assertFalse(player.commitEndState(finished::add));
            int heardBefore = heard.size();
            player.skip();
            player.skip();
            player.advance(400, cue -> fail("Skipped timeline replayed audio"));
            assertEquals(heardBefore, heard.size());
            assertTrue(player.commitEndState(finished::add));
            assertFalse(player.commitEndState(finished::add));
        }
        assertEquals(4, finished.size());
        assertTrue(finished.stream().allMatch(finished.get(0)::equals));
        assertEquals(timeline.storyCue().endFlags(), finished.get(0).flags());
    }

    @Test void durableReceiptPersistsWithEndingFlagsAndSuppressesAnotherPlaybackCommit() throws Exception {
        var timeline = fixture();
        var starter = SaveSlots.newRun(428L, new ContentId("rogueknight:room/ashwick-entry"), 224, 52);
        var file = new SaveStore(temp.resolve("prologue.json"));
        var run = new RunProgress(starter);
        var early = new CutscenePlayer(timeline);
        early.skip();
        early.commitEndState(end -> assertTrue(end.commitTo(run)));
        assertTrue(run.autosave().flush(() -> run.snapshot(starter.player(), 0), file::write));

        var reloaded = new RunProgress(file.load().orElseThrow().snapshot());
        var replay = new CutscenePlayer(timeline);
        replay.advance(282, ignored -> {});
        replay.skip();
        replay.commitEndState(end -> {
            assertTrue(reloaded.flag(end.receipt()));
            assertTrue(end.flags().stream().allMatch(reloaded::flag));
            assertFalse(end.commitTo(reloaded));
        });
        assertFalse(reloaded.autosave().pending(), "A replay must not queue the same durable ending");
    }

    @Test void invalidControlDataHasSourceDiagnostic() {
        var json = """
            {"version":1,"id":"rogueknight:cinematic/invalid","durationTicks":10,"backdrops":[],
             "sprites":[],"camera":[],"captions":[],"audio":[],"advanceTicks":[5,4]}
            """;
        assertTrue(assertThrows(IllegalArgumentException.class,
            () -> CutsceneLoader.read(new StringReader(json), "control.json")).getMessage().startsWith("control.json: Advance ticks"));
    }
}

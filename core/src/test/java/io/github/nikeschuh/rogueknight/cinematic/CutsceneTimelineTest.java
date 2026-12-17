package io.github.nikeschuh.rogueknight.cinematic;

import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CutsceneTimelineTest {
    private static CutsceneTimeline fixture() throws Exception {
        try (var source = new InputStreamReader(CutsceneTimelineTest.class.getResourceAsStream("/cinematics/hearth-fixture.json"),
            StandardCharsets.UTF_8)) {
            return CutsceneLoader.read(source, "hearth-fixture.json");
        }
    }

    @Test void takesExactlyFiveSecondsAndDispatchesAllCrossedCuesOnce() throws Exception {
        var timeline = fixture();
        var player = new CutscenePlayer(timeline);
        var heard = new ArrayList<Integer>();
        player.advance(149, cue -> heard.add(cue.tick()));
        assertEquals(List.of(0, 118), heard);
        assertEquals(149, player.view().tick());
        assertEquals(264, player.view().camera().centerX());
        assertNull(player.view().caption());
        player.advance(150, cue -> heard.add(cue.tick()));
        assertEquals(299, player.tick());
        assertFalse(player.finished());
        player.advance(1, cue -> heard.add(cue.tick()));
        player.advance(Integer.MAX_VALUE, cue -> fail("An audio cue replayed"));
        assertTrue(player.finished());
        assertEquals(5 * CutsceneTimeline.TICKS_PER_SECOND, player.tick());
        assertEquals(List.of(0, 118, 222), heard);
    }

    @Test void captionCameraAndSpriteUseConsistentHalfOpenBounds() throws Exception {
        var timeline = fixture();
        assertNull(timeline.view(15).caption());
        assertEquals("The hearth is still warm.", timeline.view(16).caption().text());
        assertNull(timeline.view(116).caption());
        assertEquals(232, timeline.view(119).camera().centerX());
        assertEquals(264, timeline.view(120).camera().centerX());
        var rowan = timeline.view(0).sprites().get(0);
        assertEquals(0, rowan.frameAt(38).column());
        assertEquals(1, rowan.frameAt(39).column());
        assertEquals(0, rowan.frameAt(52).column());
    }

    @Test void skipDoesNotPlayRemainingAudioAndReportsBadInputWithSource() throws Exception {
        var timeline = fixture();
        var player = new CutscenePlayer(timeline);
        player.skip();
        player.advance(100, ignored -> fail("Skipped cue played"));
        assertTrue(player.finished());
        var invalid = """
            {"version":1,"id":"rogueknight:cinematic/invalid","durationTicks":10,"backdrops":[],
             "sprites":[],"camera":[{"startTick":0,"endTick":6,"centerX":0,"centerY":0},
               {"startTick":5,"endTick":10,"centerX":0,"centerY":0}],"captions":[],"audio":[]}
            """;
        var error = assertThrows(IllegalArgumentException.class, () -> CutsceneLoader.read(new StringReader(invalid), "broken.json"));
        assertTrue(error.getMessage().contains("broken.json: Overlapping camera"));
    }
}

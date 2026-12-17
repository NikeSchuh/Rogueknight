package io.github.nikeschuh.rogueknight.cinematic;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioSystem;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class NightmareScriptTest {
    private static CutsceneTimeline timeline() throws Exception {
        try (var reader = new InputStreamReader(
            NightmareScriptTest.class.getResourceAsStream("/cinematics/nightmare.json"), StandardCharsets.UTF_8)) {
            return CutsceneLoader.read(reader, "nightmare.json");
        }
    }

    @Test void sixContinuousShotsHaveRealArtAndWakeWithoutAThirdToll() throws Exception {
        var scene = timeline();
        assertEquals(6, scene.backdrops().size());
        int end = 0;
        for (var shot : scene.backdrops()) {
            assertEquals(end, shot.span().start());
            end = shot.span().end();
            try (var stream = getClass().getResourceAsStream("/" + shot.asset())) {
                assertNotNull(stream, shot.asset());
                var image = ImageIO.read(stream);
                assertEquals(CutsceneTimeline.WIDTH, image.getWidth());
                assertEquals(CutsceneTimeline.HEIGHT, image.getHeight());
            }
        }
        assertEquals(scene.durationTicks(), end);
        assertTrue(scene.view(256).caption().text().contains("Thou hast not my word"));
        var player = new CutscenePlayer(scene);
        var heard = new ArrayList<Integer>();
        player.advance(scene.durationTicks(), cue -> heard.add(cue.tick()));
        assertEquals(List.of(326, 474), heard);
        assertEquals(546, scene.storyCue().tick());
        assertTrue(scene.view(546).backdrop().asset().endsWith("06-waking.png"));
        assertTrue(scene.storyCue().endFlags().isEmpty());
        try (var audio = AudioSystem.getAudioInputStream(
                 getClass().getResource("/" + scene.audio().get(0).asset()))) {
            double length = audio.getFrameLength() / audio.getFormat().getFrameRate();
            assertTrue(length <= (546 - 474) / 60.0 + 1e-6);
        }
    }

    @Test void advanceVisitsEveryShotAndSkipUsesTheNaturalEndState() throws Exception {
        var scene = timeline();
        var player = new CutscenePlayer(scene);
        for (int tick : List.of(120, 246, 372, 474, 546)) {
            player.advanceBeat();
            assertEquals(tick, player.tick());
        }
        var outcomes = new ArrayList<CutsceneEndState>();
        player.advanceBeat();
        assertTrue(player.commitEndState(outcomes::add));
        var skipped = new CutscenePlayer(scene);
        skipped.skip();
        assertTrue(skipped.commitEndState(outcomes::add));
        assertEquals(outcomes.get(0), outcomes.get(1));
    }
}

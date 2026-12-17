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
        assertEquals(List.of(58, 326, 474), heard);
        assertEquals(546, scene.storyCue().tick());
        assertTrue(scene.view(546).backdrop().asset().endsWith("06-waking.png"));
        assertTrue(scene.storyCue().endFlags().isEmpty());
        try (var audio = AudioSystem.getAudioInputStream(
                 getClass().getResource("/" + scene.audio().get(2).asset()))) {
            double length = audio.getFrameLength() / audio.getFormat().getFrameRate();
            assertTrue(length <= (546 - 474) / 60.0 + 1e-6);
        }
    }

    @Test void nightmareComposesAlignedHearthAndEveryAuthoredActorClip() throws Exception {
        var scene = timeline();
        assertTrue(scene.view(30).backdrop().asset().endsWith("hearth-plate.png"));
        assertTrue(scene.view(180).sprites().get(0).asset().endsWith("hearth-shadow.png"));
        for (var stem : List.of("elin-idle", "elin-walk", "elin-turn", "veyr-arrival", "veyr-reach")) {
            var placements = scene.sprites().stream().filter(c -> c.asset().endsWith("/" + stem + ".png")).toList();
            assertFalse(placements.isEmpty(), stem);
            for (var clip : placements) {
                try (var sheet = getClass().getResourceAsStream("/" + clip.asset());
                     var metadata = getClass().getResourceAsStream("/" + clip.asset().replace(".png", ".json"))) {
                    assertNotNull(sheet, stem);
                    assertNotNull(metadata, stem);
                    var image = ImageIO.read(sheet);
                    assertEquals(clip.height() * 3, image.getHeight());
                    int cell = stem.startsWith("veyr") ? 64 : 32;
                    assertEquals(cell, clip.width());
                    assertEquals(cell, clip.height());
                    var data = new String(metadata.readAllBytes(), StandardCharsets.UTF_8);
                    var bounds = new io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator.AtlasBounds(
                        0, 0, image.getWidth(), image.getHeight(), image.getWidth(), image.getHeight(), false);
                    assertEquals(List.of(), io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator.validate(data, bounds, false));
                    var authored = new com.badlogic.gdx.utils.JsonReader().parse(data);
                    var facing = List.of("south", "west", "north").get(clip.row());
                    var row = authored.get("rows").get(facing);
                    assertEquals(authored.get("pivot").getInt(0), clip.pivotX());
                    assertEquals(authored.get("pivot").getInt(1), clip.pivotY());
                    assertEquals(row.size, clip.frames().size());
                    for (int i = 0; i < row.size; i++) {
                        assertEquals(row.get(i).getInt("column"), clip.frames().get(i).column());
                        assertEquals(Math.max(1, Math.round(row.get(i).getInt("durationMs") * .060f)),
                            clip.frames().get(i).durationTicks());
                    }
                }
            }
        }
        try (var shadow = getClass().getResourceAsStream("/cinematics/nightmare/hearth-shadow.png")) {
            assertNotNull(shadow);
            var image = ImageIO.read(shadow);
            assertEquals(320, image.getWidth());
            assertEquals(180, image.getHeight());
            int transparent = 0, visible = 0;
            for (int y = 0; y < 180; y++) for (int x = 0; x < 320; x++) {
                if ((image.getRGB(x, y) >>> 24) == 0) transparent++;
                else visible++;
            }
            assertTrue(visible > 100 && transparent > 10000, "Shadow must not replace the hearth plate");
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

package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.story.MorningRoutine;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class AbductionTest {
    private static CutsceneTimeline timeline(Abduction.Prop prop) throws Exception {
        try (var source = AbductionTest.class.getResourceAsStream("/" + prop.resource());
             var reader = new InputStreamReader(source, StandardCharsets.UTF_8)) {
            return CutsceneLoader.read(reader, prop.resource());
        }
    }

    @Test void bothRealScenesHaveFiveShotsAndShowOnlyTheChosenClueAtTheThirdToll() throws Exception {
        for (var prop : Abduction.Prop.values()) {
            var film = timeline(prop);
            int toll = Abduction.THIRD_TOLL_TICK;
            assertEquals(List.of(0, 105, 228, toll, 453), film.backdrops().stream().map(shot -> shot.span().start()).toList());
            assertEquals(5, film.captions().size());
            assertEquals(5, film.camera().size());
            assertEquals(toll, film.storyCue().tick());
            assertEquals(List.of(59, 174, toll), film.audio().stream().map(CutsceneTimeline.AudioCue::tick).toList());
            assertTrue(film.audio().get(2).asset().endsWith("/iron-bell.wav"));
            assertTrue(film.storyCue().endFlags().contains(new ContentId(prop.outcomeId())));
            assertFalse(assetsAt(film, 297).contains(prop.markAsset()), "Elin has not finished making the mark yet");
            assertTrue(assetsAt(film, toll - 1).contains(prop.markAsset()), "Clue predates the seizure by choice");
            assertTrue(assetsAt(film, toll).contains("sprites/actors/elin-turn.png"));
            assertTrue(assetsAt(film, toll).contains("sprites/actors/veyr-reach.png"));
            var reaching = film.view(toll).sprites().stream()
                .filter(sprite -> sprite.asset().endsWith("veyr-reach.png")).findFirst().orElseThrow();
            assertEquals(2, reaching.frameAt(toll).column(), "Veyr's contact pose starts on the bell tick");
            var seized = assetsAt(film, 392);
            assertTrue(seized.contains(prop.markAsset()));
            assertFalse(seized.stream().anyMatch(a -> a.contains("/elin-") || a.contains("/veyr-")));
            var after = assetsAt(film, film.durationTicks() - 1);
            assertTrue(after.contains(prop.markAsset()));
            for (var other : Abduction.Prop.values()) if (other != prop) assertFalse(after.contains(other.markAsset()));
            for (var clip : film.sprites()) try (var source = getClass().getResourceAsStream("/" + clip.asset())) {
                assertNotNull(source, clip.asset());
                var image = ImageIO.read(source);
                for (var frame : clip.frames()) {
                    assertTrue((frame.column() + 1) * clip.width() <= image.getWidth());
                    assertTrue((clip.row() + 1) * clip.height() <= image.getHeight());
                }
            }
            for (var cue : film.audio()) try (var source = getClass().getResourceAsStream("/" + cue.asset())) {
                assertNotNull(source, cue.asset());
                try (var audio = AudioSystem.getAudioInputStream(new BufferedInputStream(source))) {
                    assertTrue(audio.getFrameLength() > 0, "A toll is not an empty audio file");
                }
            }
        }
    }

    @Test void naturalPlaybackAndSkipAgreeAndChosenPropSurvivesReload() throws Exception {
        for (var prop : Abduction.Prop.values()) {
            var film = timeline(prop);
            var original = SaveSlots.newRun(73, RoomTravel.COTTAGE, 120, 60);
            var run = new RunProgress(original);
            assertTrue(Abduction.forRun(run).isEmpty());
            assertTrue(run.commitChoice(MorningRoutine.BEDSIDE, new ContentId(MorningRoutine.BEDSIDE.value() + "/ask-bell")));
            var kit = prop == Abduction.Prop.HANDBELL ? MorningRoutine.HAND_BELL : MorningRoutine.CHALK;
            assertTrue(run.commitChoice(MorningRoutine.KIT, kit));
            assertTrue(Abduction.forRun(run).isEmpty());
            assertTrue(run.dialogueFlag(MorningRoutine.EXCHANGE_FINISHED, true));

            var restored = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.autosaveSnapshot(original, 1))));
            assertEquals(prop, Abduction.forRun(restored).orElseThrow());
            var heard = new ArrayList<Integer>();
            var natural = new CutscenePlayer(film);
            natural.advance(359, cue -> heard.add(cue.tick()));
            assertFalse(natural.reachedStoryCue());
            natural.advance(1, cue -> heard.add(cue.tick()));
            assertTrue(natural.reachedStoryCue());
            natural.advance(390, cue -> heard.add(cue.tick()));
            assertEquals(List.of(59, 174, 360), heard);
            assertTrue(natural.commitEndState(end -> assertTrue(end.commitTo(run))));
            assertFalse(natural.commitEndState(end -> fail("committed twice")));

            var skipped = new CutscenePlayer(film);
            skipped.skip();
            assertTrue(skipped.commitEndState(end -> assertTrue(end.commitTo(restored))));
            assertEquals(run.worldFlags(), restored.worldFlags());
            assertTrue(restored.flag(new ContentId(prop.outcomeId())));
            assertTrue(restored.flag(new ContentId("rogueknight:flag/elin-abducted")));
        }
    }

    private static List<String> assetsAt(CutsceneTimeline film, int tick) {
        return film.view(tick).sprites().stream().map(CutsceneTimeline.SpriteClip::asset).toList();
    }
}

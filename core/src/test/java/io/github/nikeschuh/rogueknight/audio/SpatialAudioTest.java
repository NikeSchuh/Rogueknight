package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.audio.Sound;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.audio.SpatialAudio.Cue;
import io.github.nikeschuh.rogueknight.audio.SpatialAudio.Priority;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

final class SpatialAudioTest {
    private static final Point CENTER = new Point(0, 0);

    @Test
    void attenuationAndPanAreBasedOnListenerDistanceAndSide() {
        var near = SpatialAudio.at(CENTER, new Point(-12, 0), Priority.NORMAL);
        var far = SpatialAudio.at(CENTER, new Point(110, 0), Priority.NORMAL);
        assertTrue(near.gain() > far.gain() && far.gain() > 0);
        assertTrue(near.pan() < 0 && far.pan() > 0);
        assertEquals(0f, SpatialAudio.at(CENTER, new Point(193, 0), Priority.NORMAL).gain());
    }

    @Test
    void saturatedCrowdLeavesAReservedBossVoiceAndIsDucked() {
        var mixer = new AudioBuses();
        var spatial = new SpatialAudio(mixer);
        var played = new ArrayList<Float>();
        var moves = new ArrayList<Float>();
        Sound sound = (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
            (obj, method, args) -> switch (method.getName()) {
                case "play" -> {
                    played.add((float) args[0]);
                    yield (long) played.size();
                }
                case "setPan" -> {
                    moves.add((float) args[2]);
                    yield null;
                }
                default -> null;
            });
        var normal = new Cue("impact", Bus.COMBAT, sound, 20, 8, Priority.NORMAL);
        var boss = new Cue("boss", Bus.COMBAT, sound, 10, 20, Priority.BOSS);
        for (int i = 0; i < 4; i++) assertTrue(spatial.play(normal, i, CENTER));
        for (int i = 4; i < 30; i++) assertFalse(spatial.play(normal, i, CENTER));
        assertTrue(spatial.play(boss, 42, CENTER));
        assertEquals(5, spatial.activeVoices());
        assertEquals(.9f, played.get(4), .00001);
        assertEquals(5, moves.size());
        for (int i = 0; i < 4; i++) assertEquals(.044f, moves.get(i), .00001);
        assertEquals(.9f, moves.get(4), .00001);
        assertFalse(spatial.play(boss, 42, CENTER));
        spatial.step(10, CENTER);
        assertEquals(4, spatial.activeVoices());
        assertEquals(.22f, moves.get(moves.size() - 1), .00001);
    }

    @Test
    void repeatTimersArePerEmitterAndDoNotBlockAnotherSource() {
        var spatial = new SpatialAudio(new AudioBuses());
        Sound sound = (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
            (obj, method, args) -> method.getName().equals("play") ? 1L : null);
        var cue = new Cue("repeat", Bus.COMBAT, sound, 2, 8, Priority.NORMAL);
        assertTrue(spatial.play(cue, 1, CENTER));
        assertFalse(spatial.play(cue, 1, CENTER));
        assertTrue(spatial.play(cue, 2, CENTER));
        spatial.step(7, CENTER);
        assertEquals(0, spatial.activeVoices());
        assertFalse(spatial.play(cue, 1, CENTER));
        spatial.step(8, CENTER);
        assertTrue(spatial.play(cue, 1, CENTER));
        spatial.clear();
        assertTrue(spatial.play(cue, 1, CENTER));
    }
}

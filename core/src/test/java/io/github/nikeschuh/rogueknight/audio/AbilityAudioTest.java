package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.audio.Sound;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioSystem;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class AbilityAudioTest {
    @Test
    void heldBowKeepsExactlyOneLoopThenStopsOnlyThatVoice() {
        var mix = new AudioBuses();
        var heard = new ArrayList<String>();
        var levels = new ArrayList<Float>();
        var owner = new AbilityAudio(mix, new SpatialAudio(mix), file -> record(file, heard, levels));
        assertTrue(owner.beginBowHold());
        assertFalse(owner.beginBowHold());
        mix.setMasterGain(.5f);
        mix.setMuted(Bus.COMBAT, true);
        assertFalse(owner.beginBowHold());
        assertTrue(owner.stopBowHold());
        assertFalse(owner.stopBowHold());
        assertFalse(owner.beginBowHold());
        assertFalse(owner.stopBowHold());
        assertEquals(List.of(.075f, .0375f, 0f), levels);
        assertEquals(List.of("bow-tension-loop.wav:loop", "bow-tension-loop.wav:stop:18"), heard);
        owner.dispose();
        assertEquals("bow-tension-loop.wav:dispose", heard.get(2));
    }

    @Test
    void releasesAndBothSpringContactsUseDistinctOneShotsAndThrottleDuplicates() {
        var mix = new AudioBuses();
        var mixer = new SpatialAudio(mix);
        var heard = new ArrayList<String>();
        var owner = new AbilityAudio(mix, mixer, file -> record(file, heard, new ArrayList<>()));
        var at = new Point(1, 0);
        mixer.step(10, new Point(0, 0));
        for (var cue : AbilityAudio.Cue.values()) assertTrue(owner.play(cue, 1, at));
        assertFalse(owner.play(AbilityAudio.Cue.BOW_RELEASE, 1, at));
        assertEquals(List.of("bow-release.wav:play", "spell-release.wav:play", "spring-arm.wav:play", "spring-snap.wav:play"), heard);
        mixer.step(80, at);
        assertEquals(0, mixer.activeVoices());
        owner.dispose();
    }

    @Test
    void bundledWavesAreDistinctAndMatchTheirRuntimeEnvelopeAndLoopSeam() throws Exception {
        var signatures = new java.util.HashSet<Integer>();
        for (var cue : AbilityAudio.Cue.values()) {
            var samples = samples(cue.file(), cue.durationMillis());
            assertTrue(signatures.add(java.util.Arrays.hashCode(samples)));
            assertEquals(0, samples[0]);
            assertEquals(0, samples[samples.length - 1]);
        }
        var held = samples(AbilityAudio.BOW_TENSION_FILE, 500);
        int closure = Math.abs(held[0] - held[held.length - 1]);
        assertTrue(closure <= Math.max(Math.abs(held[1] - held[0]), 8), "loop has no amplitude step");
    }

    private static short[] samples(String file, int millis) throws Exception {
        var resource = AbilityAudio.class.getClassLoader().getResource(file);
        assertNotNull(resource, file);
        try (var clip = AudioSystem.getAudioInputStream(resource)) {
            assertEquals(24_000f, clip.getFormat().getSampleRate());
            assertEquals(1, clip.getFormat().getChannels());
            assertEquals(16, clip.getFormat().getSampleSizeInBits());
            int count = 24 * millis;
            assertEquals(count, clip.getFrameLength());
            var raw = ByteBuffer.wrap(clip.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
            var samples = new short[count];
            raw.asShortBuffer().get(samples);
            return samples;
        }
    }

    private static Sound record(String file, List<String> heard, List<Float> levels) {
        String name = file.substring(file.lastIndexOf('/') + 1);
        return (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
            (obj, method, args) -> switch (method.getName()) {
                case "loop", "play" -> {
                    heard.add(name + ":" + method.getName());
                    levels.add((float) args[0]);
                    yield 18L;
                }
                case "setVolume" -> { levels.add((float) args[1]); yield null; }
                case "stop" -> { heard.add(name + ":stop:" + args[0]); yield null; }
                case "dispose" -> { heard.add(name + ":dispose"); yield null; }
                default -> null;
            });
    }
}

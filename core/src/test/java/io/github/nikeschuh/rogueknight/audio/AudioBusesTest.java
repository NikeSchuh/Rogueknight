package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class AudioBusesTest {
    @Test
    void allFourCuesUseTheirOwnGainAndMutingDoesNotChangeOtherVoices() {
        var mixer = new AudioBuses();
        var volumes = new ArrayList<Float>();
        var shot = stub(Sound.class, (method, args) -> switch (method) {
            case "play" -> {
                volumes.add((float) args[0]);
                yield (long) volumes.size();
            }
            case "setVolume" -> {
                volumes.add((float) args[1]);
                yield null;
            }
            default -> null;
        });
        float gain = .25f;
        for (var bus : Bus.values()) {
            mixer.setGain(bus, gain);
            assertTrue(mixer.play(bus, shot, .8f) >= 0);
            gain += .25f;
        }
        assertEquals(List.of(.2f, .4f, .6f, .8f), volumes);
        mixer.setMuted(Bus.INTERFACE, true);
        assertEquals(0f, volumes.get(4));
        assertEquals(-1, mixer.play(Bus.INTERFACE, shot, 1));
        assertEquals(.75f, mixer.mix(Bus.INTERFACE).gain());
        mixer.play(Bus.COMBAT, shot, .8f);
        assertEquals(.8f, volumes.get(5));
        mixer.setMuted(Bus.INTERFACE, false);
        assertEquals(.6f, volumes.get(6));
        assertEquals(.5f, mixer.mix(Bus.AMBIENCE).volume());
    }

    @Test
    void mutingStreamingMusicDoesNotStopOrRestartIt() {
        var mixer = new AudioBuses();
        var calls = new ArrayList<String>();
        var volumes = new ArrayList<Float>();
        var music = stub(Music.class, (name, args) -> {
            calls.add(name);
            if (name.equals("setVolume")) volumes.add((float) args[0]);
            return null;
        });
        mixer.setGain(Bus.MUSIC, .5f);
        mixer.stream(Bus.MUSIC, music, .5f, true);
        mixer.setMuted(Bus.MUSIC, true);
        mixer.setMuted(Bus.MUSIC, false);
        assertEquals(List.of("setVolume", "setLooping", "play", "setVolume", "setVolume"), calls);
        assertEquals(List.of(.25f, 0f, .25f), volumes);
        mixer.stopAll();
        assertEquals("stop", calls.get(5));
    }

    @Test
    void gainsClampAndMutingNeverChangesStoredGain() {
        var mixer = new AudioBuses();
        mixer.setMuted(Bus.AMBIENCE, true);
        mixer.setGain(Bus.AMBIENCE, 3f);
        assertEquals(1f, mixer.mix(Bus.AMBIENCE).gain());
        assertEquals(0f, mixer.mix(Bus.AMBIENCE).volume());
        mixer.setGain(Bus.AMBIENCE, -.5f);
        mixer.setMuted(Bus.AMBIENCE, false);
        assertEquals(0f, mixer.mix(Bus.AMBIENCE).volume());
        assertThrows(IllegalArgumentException.class, () -> mixer.setGain(Bus.MUSIC, Float.NaN));
    }

    private interface Call { Object run(String name, Object[] args); }

    private <T> T stub(Class<T> type, Call handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{ type },
            (ignored, method, args) -> handler.run(method.getName(), args)));
    }
}

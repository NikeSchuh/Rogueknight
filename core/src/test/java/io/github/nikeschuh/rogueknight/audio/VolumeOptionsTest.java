package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.audio.VolumeOptions.Channel;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VolumeOptionsTest {
    @Test
    void previewsAffectPlayingSoundsAndStreamsAndCancelRestoresAllLevels() {
        var mix = new AudioBuses();
        var staged = new HashMap<>(Map.of("volume-master", 80, "volume-combat", 75, "volume-music", 50));
        var stored = new HashMap<>(staged);
        var options = new VolumeOptions(mix, prefs(stored, staged));
        var soundVolumes = new ArrayList<Float>();
        var musicVolumes = new ArrayList<Float>();
        mix.play(Bus.COMBAT, (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
            (obj, method, args) -> switch (method.getName()) {
                case "play" -> { soundVolumes.add((Float) args[0]); yield 1L; }
                case "setVolume" -> soundVolumes.add((Float) args[1]);
                default -> null;
            }), 1f);
        mix.stream(Bus.MUSIC, (Music) Proxy.newProxyInstance(Music.class.getClassLoader(), new Class<?>[]{Music.class},
            (obj, method, args) -> {
                if (method.getName().equals("setVolume")) musicVolumes.add((Float) args[0]);
                return null;
            }), 1f, true);
        assertEquals(.6f, soundVolumes.get(0), .00001);
        assertEquals(.4f, musicVolumes.get(0), .00001);

        options.begin();
        options.preview(Channel.MASTER, 50);
        options.preview(Channel.COMBAT, 20);
        options.preview(Channel.MUSIC, 10);
        assertEquals(.1f, soundVolumes.get(soundVolumes.size() - 1), .00001);
        assertEquals(.05f, musicVolumes.get(musicVolumes.size() - 1), .00001);
        assertEquals(80, stored.get("volume-master"));
        options.cancel();
        assertEquals(.6f, soundVolumes.get(soundVolumes.size() - 1), .00001);
        assertEquals(.4f, musicVolumes.get(musicVolumes.size() - 1), .00001);
        assertEquals(80, options.value(Channel.MASTER));
        assertEquals(75, options.value(Channel.COMBAT));
    }

    @Test
    void applyFlushesEveryChannelAndFreshStartupRestoresThemWithoutChangingMute() {
        var stored = new HashMap<String, Integer>();
        var old = new AudioBuses();
        old.setMuted(Bus.INTERFACE, true);
        var options = new VolumeOptions(old, prefs(stored, new HashMap<>()));
        options.begin();
        for (var channel : Channel.values()) options.preview(channel, (channel.ordinal() + 1) * 13);
        assertTrue(stored.isEmpty());
        options.apply();
        assertEquals(5, stored.size());
        assertTrue(old.mix(Bus.INTERFACE).muted());

        var fresh = new AudioBuses();
        var loaded = new VolumeOptions(fresh, prefs(stored, new HashMap<>(stored)));
        for (var channel : Channel.values()) assertEquals((channel.ordinal() + 1) * 13, loaded.value(channel));
        loaded.begin();
        loaded.preview(Channel.MASTER, -100);
        assertEquals(0f, fresh.volume(Bus.COMBAT));
        loaded.cancel();
        assertEquals(.13f * .65f, fresh.volume(Bus.COMBAT), .00001);
        assertEquals(13, stored.get("volume-master"));
    }

    private static Preferences prefs(Map<String, Integer> stored, Map<String, Integer> working) {
        return (Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
            new Class<?>[]{Preferences.class}, (obj, method, args) -> switch (method.getName()) {
                case "getInteger" -> working.getOrDefault((String) args[0], args.length == 2 ? (Integer) args[1] : 0);
                case "putInteger" -> { working.put((String) args[0], (Integer) args[1]); yield obj; }
                case "flush" -> { stored.putAll(working); yield null; }
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }
}

package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Objects;

/** Render-thread audio routing. The assets' owner, not the mixer, disposes audio files. */
public final class AudioBuses {
    public enum Bus { MUSIC, AMBIENCE, INTERFACE, COMBAT }

    public record Mix(float gain, boolean muted) {
        public Mix {
            if (!Float.isFinite(gain)) throw new IllegalArgumentException("Gain must be finite");
            gain = Math.max(0, Math.min(1, gain));
        }
        public float volume() { return muted ? 0f : gain; }
    }

    private static final class Voice {
        final Sound sound;
        final long id;
        float level;
        Voice(Sound sound, long id, float level) {
            this.sound = sound;
            this.id = id;
            this.level = level;
        }
    }
    private record Stream(Music music, float level) {}

    private static final int MAX_VOICES_PER_BUS = 16;
    private float masterGain = 1f;
    private final EnumMap<Bus, Mix> settings = new EnumMap<>(Bus.class);
    private final EnumMap<Bus, ArrayDeque<Voice>> voices = new EnumMap<>(Bus.class);
    private final EnumMap<Bus, Stream> streams = new EnumMap<>(Bus.class);

    public AudioBuses() {
        for (var bus : Bus.values()) {
            settings.put(bus, new Mix(1f, false));
            voices.put(bus, new ArrayDeque<>());
        }
    }

    public float masterGain() { return masterGain; }
    public void setMasterGain(float gain) {
        masterGain = level(gain);
        for (var bus : Bus.values()) applyGain(bus);
    }
    public float volume(Bus bus) { return masterGain * mix(bus).volume(); }

    public Mix mix(Bus bus) { return settings.get(Objects.requireNonNull(bus)); }
    public void setGain(Bus bus, float gain) { set(bus, new Mix(gain, mix(bus).muted())); }
    public void setMuted(Bus bus, boolean muted) { set(bus, new Mix(mix(bus).gain(), muted)); }

    private void set(Bus bus, Mix mix) {
        settings.put(bus, mix);
        applyGain(bus);
    }

    private void applyGain(Bus bus) {
        float gain = volume(bus);
        for (var voice : voices.get(bus)) voice.sound.setVolume(voice.id, gain * voice.level);
        var stream = streams.get(bus);
        if (stream != null) stream.music().setVolume(gain * stream.level());
    }

    public long play(Bus bus, Sound sound, float level) {
        return play(bus, sound, level, 0f, false, false);
    }

    long playSpatial(Bus bus, Sound sound, float level, float pan) {
        return play(bus, sound, level, pan, true, false);
    }

    long loop(Bus bus, Sound sound, float level) {
        return play(bus, sound, level, 0f, false, true);
    }

    private long play(Bus bus, Sound sound, float level, float pan, boolean positioned, boolean looping) {
        Objects.requireNonNull(sound, "sound");
        level = level(level);
        float volume = volume(bus) * level;
        if (volume == 0f) return -1;
        var active = voices.get(bus);
        if (active.size() == MAX_VOICES_PER_BUS) {
            var oldest = active.removeFirst();
            oldest.sound.stop(oldest.id);
        }
        long id = looping ? sound.loop(volume)
            : positioned ? sound.play(volume, 1f, pan) : sound.play(volume);
        if (id >= 0) active.addLast(new Voice(sound, id, level));
        return id;
    }

    void moveVoice(Bus bus, Sound sound, long id, float level, float pan) {
        for (var voice : voices.get(bus)) {
            if (voice.id == id && voice.sound == sound) {
                voice.level = level(level);
                voice.sound.setPan(id, pan, volume(bus) * voice.level);
                return;
            }
        }
    }

    void stopVoice(Bus bus, Sound sound, long id) {
        voices.get(bus).removeIf(voice -> voice.id == id && voice.sound == sound);
        sound.stop(id);
    }

    /** At most one streaming track per bus; muted tracks continue silently at their existing cursor. */
    public void stream(Bus bus, Music music, float level, boolean looping) {
        Objects.requireNonNull(music, "music");
        level = level(level);
        var old = streams.remove(bus);
        if (old != null) old.music().stop();
        music.setVolume(volume(bus) * level);
        music.setLooping(looping);
        music.play();
        streams.put(bus, new Stream(music, level));
    }

    public void stop(Bus bus) {
        mix(bus);
        var stream = streams.remove(bus);
        if (stream != null) stream.music().stop();
        var active = voices.get(bus);
        for (var voice : active) voice.sound.stop(voice.id);
        active.clear();
    }

    public void stopAll() { for (var bus : Bus.values()) stop(bus); }

    private static float level(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("Source level must be finite");
        return Math.max(0, Math.min(1, value));
    }
}

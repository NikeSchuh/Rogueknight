package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.audio.Sound;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Positional one-shots with reserved boss headroom. Times are room simulation ticks. */
public final class SpatialAudio {
    public enum Priority { NORMAL, BOSS }
    public static final int NORMAL_CAP = 4;
    public static final int BOSS_CAP = 2;
    public static final float CROWD_LIMIT = .22f;
    public static final float CROWD_UNDER_BOSS = .20f;
    private static final double HEAR_RANGE = 192;
    private static final double FULL_RANGE = 24;
    private static final int MAX_REPEAT_KEYS = 256;

    public record Cue(String id, Bus bus, Sound sound, int durationTicks, int repeatTicks, Priority priority) {
        public Cue {
            Objects.requireNonNull(id);
            Objects.requireNonNull(bus);
            Objects.requireNonNull(sound);
            Objects.requireNonNull(priority);
            if (durationTicks < 1 || repeatTicks < 1) throw new IllegalArgumentException("Invalid audio cue timing");
        }
    }

    record SpatialMix(float gain, float pan) {}
    private record Voice(Cue cue, Point source, long id, long expiresAt) {}
    private record RepeatKey(String cue, long emitter) {}

    private final AudioBuses buses;
    private final List<Voice> active = new ArrayList<>();
    private final Map<RepeatKey, Long> nextAllowed = new HashMap<>();
    private long tick;
    private Point listener = new Point(0, 0);

    public SpatialAudio(AudioBuses buses) { this.buses = Objects.requireNonNull(buses); }

    static SpatialMix at(Point listener, Point source, Priority priority) {
        double dx = source.x() - listener.x();
        double distance = Math.hypot(dx, source.y() - listener.y());
        double linear = Math.max(0, Math.min(1, (HEAR_RANGE - distance) / (HEAR_RANGE - FULL_RANGE)));
        float gain = priority == Priority.BOSS ? (float) (.66 + .24 * linear * linear)
            : (float) (CROWD_LIMIT * linear * linear);
        float pan = (float) Math.max(-1, Math.min(1, dx / 120)) * (priority == Priority.BOSS ? .4f : .8f);
        return new SpatialMix(gain, pan);
    }

    public void step(long now, Point listener) {
        if (now < tick) throw new IllegalArgumentException("Audio ticks must advance");
        this.tick = now;
        this.listener = Objects.requireNonNull(listener);
        active.removeIf(voice -> {
            if (voice.expiresAt() > tick) return false;
            buses.stopVoice(voice.cue().bus(), voice.cue().sound(), voice.id());
            return true;
        });
        nextAllowed.values().removeIf(until -> until <= tick);
        refresh();
    }

    public boolean play(Cue cue, long emitter, Point source) {
        var key = new RepeatKey(cue.id(), emitter);
        if (nextAllowed.containsKey(key) || nextAllowed.size() >= (cue.priority() == Priority.BOSS ? MAX_REPEAT_KEYS : MAX_REPEAT_KEYS - BOSS_CAP)) return false;
        int limit = cue.priority() == Priority.BOSS ? BOSS_CAP : NORMAL_CAP;
        if (active.stream().filter(voice -> voice.cue().priority() == cue.priority()).count() >= limit) return false;
        var spatial = at(listener, source, cue.priority());
        boolean alreadyDucked = crowdDucked();
        float gain = spatial.gain() * (cue.priority() == Priority.NORMAL && alreadyDucked ? CROWD_UNDER_BOSS : 1f);
        long id = buses.playSpatial(cue.bus(), cue.sound(), gain, spatial.pan());
        if (id < 0) return false;
        active.add(new Voice(cue, source, id, tick + cue.durationTicks()));
        nextAllowed.put(key, tick + cue.repeatTicks());
        if (cue.priority() == Priority.BOSS) refresh();
        return true;
    }

    private boolean crowdDucked() {
        return active.stream().anyMatch(voice -> voice.cue().priority() == Priority.BOSS
            && buses.volume(voice.cue().bus()) > 0);
    }

    private void refresh() {
        boolean duck = crowdDucked();
        for (var voice : active) {
            var spatial = at(listener, voice.source(), voice.cue().priority());
            float gain = spatial.gain() * (duck && voice.cue().priority() == Priority.NORMAL ? CROWD_UNDER_BOSS : 1f);
            buses.moveVoice(voice.cue().bus(), voice.cue().sound(), voice.id(), gain, spatial.pan());
        }
    }

    public void stop(Cue cue) {
        active.removeIf(voice -> {
            if (voice.cue() != cue) return false;
            buses.stopVoice(cue.bus(), cue.sound(), voice.id());
            return true;
        });
    }

    public int activeVoices() { return active.size(); }

    public void clear() {
        for (var voice : active) buses.stopVoice(voice.cue().bus(), voice.cue().sound(), voice.id());
        active.clear();
        nextAllowed.clear();
        tick = 0;
    }
}

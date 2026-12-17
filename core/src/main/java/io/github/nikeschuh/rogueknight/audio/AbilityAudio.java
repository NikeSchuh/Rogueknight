package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;

import java.util.EnumMap;
import java.util.Objects;
import java.util.function.Function;

/** Presentation-only foley. The simulation owns when the bow is held and when each ability makes contact. */
public final class AbilityAudio implements Disposable {
    public enum Cue {
        BOW_RELEASE("bow-release", 190), SPELL_RELEASE("spell-release", 280),
        SPRING_ARM("spring-arm", 100), SPRING_SNAP("spring-snap", 150);

        private final String file;
        private final int durationMillis;
        Cue(String stem, int durationMillis) {
            this.file = "audio/combat/" + stem + ".wav";
            this.durationMillis = durationMillis;
        }

        public String file() { return file; }
        public int durationMillis() { return durationMillis; }
    }

    public static final String BOW_TENSION_FILE = "audio/combat/bow-tension-loop.wav";

    private final AudioBuses buses;
    private final SpatialAudio spatial;
    private final Function<String, Sound> load;
    private final EnumMap<Cue, SpatialAudio.Cue> oneShots = new EnumMap<>(Cue.class);
    private Sound tension;
    private long tensionVoice = -1;
    private boolean bowHeld;

    AbilityAudio(AudioBuses buses, SpatialAudio spatial, Function<String, Sound> load) {
        this.buses = Objects.requireNonNull(buses);
        this.spatial = Objects.requireNonNull(spatial);
        this.load = Objects.requireNonNull(load);
    }

    /** Idempotent: the draw-to-hold transition and facing changes must not restart the voice. */
    public boolean beginBowHold() {
        if (bowHeld) return false;
        bowHeld = true;
        if (buses.volume(Bus.COMBAT) <= 0f) return false;
        if (tension == null) tension = load.apply(BOW_TENSION_FILE);
        tensionVoice = buses.loop(Bus.COMBAT, tension, .075f);
        return tensionVoice >= 0;
    }

    /** Safe to call for every interrupt or release, even if audio was muted or had no voice. */
    public boolean stopBowHold() {
        bowHeld = false;
        if (tensionVoice < 0) return false;
        buses.stopVoice(Bus.COMBAT, tension, tensionVoice);
        tensionVoice = -1;
        return true;
    }

    public boolean play(Cue cue, long emitter, Point point) {
        var clip = oneShots.computeIfAbsent(cue, key -> new SpatialAudio.Cue(
            "ability-" + key.name(), Bus.COMBAT, load.apply(key.file()),
            (key.durationMillis() * 60 + 999) / 1000, 3, SpatialAudio.Priority.NORMAL));
        return spatial.play(clip, emitter, point);
    }

    @Override public void dispose() {
        stopBowHold();
        for (var clip : oneShots.values()) {
            spatial.stop(clip);
            clip.sound().dispose();
        }
        oneShots.clear();
        if (tension != null) {
            tension.dispose();
            tension = null;
        }
    }
}

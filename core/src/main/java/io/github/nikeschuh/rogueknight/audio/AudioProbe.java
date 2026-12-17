package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.world.FootstepSurface;

import java.util.EnumMap;
import java.util.Locale;

/** Original test sounds; loaded on demand, not background music. */
public final class AudioProbe implements Disposable {
    private final EnumMap<Bus, Sound> cues = new EnumMap<>(Bus.class);
    private final AudioBuses buses;
    private final EnumMap<InterfaceCue, Sound> interfaceSounds = new EnumMap<>(InterfaceCue.class);
    private final SpatialAudio spatial;
    private final AbilityAudio ability;
    private SpatialAudio.Cue probeImpact;
    private final EnumMap<CombatSound, SpatialAudio.Cue> combat = new EnumMap<>(CombatSound.class);
    private SpatialAudio.Cue bossWarning;
    private final EnumMap<FootstepSurface, SpatialAudio.Cue> footsteps = new EnumMap<>(FootstepSurface.class);
    private SpatialAudio.Cue lastFootstep;
    private Bus previewBus;
    private long previewId = -1;

    public AudioProbe(AudioBuses buses) {
        this.buses = buses;
        spatial = new SpatialAudio(buses);
        ability = new AbilityAudio(buses, spatial, file -> Gdx.audio.newSound(Gdx.files.classpath(file)));
    }

    public void spatialStep(long tick, Point listener) { spatial.step(tick, listener); }
    public AbilityAudio abilityAudio() { return ability; }
    public void clearSpatial() { ability.stopBowHold(); spatial.clear(); lastFootstep = null; }
    public int activeSpatialVoices() { return spatial.activeVoices(); }

    public boolean combatImpact(long actor, Point source) {
        if (probeImpact == null) probeImpact = new SpatialAudio.Cue("crowd-fixture", Bus.COMBAT, cue(Bus.COMBAT),
            27, 8, SpatialAudio.Priority.NORMAL);
        return spatial.play(probeImpact, actor, source);
    }

    public boolean combat(CombatSound effect, long actor, Point source) {
        var clip = combat.computeIfAbsent(effect, e -> new SpatialAudio.Cue(
            e.name(), Bus.COMBAT, Gdx.audio.newSound(Gdx.files.classpath(e.file())),
            e.durationTicks(), e.repeatTicks(), SpatialAudio.Priority.NORMAL));
        return spatial.play(clip, actor, source);
    }

    public boolean footstep(FootstepSurface surface, long actor, Point source) {
        var clip = footsteps.computeIfAbsent(surface, value -> new SpatialAudio.Cue("step-" + value,
            Bus.AMBIENCE, Gdx.audio.newSound(Gdx.files.classpath(value.file())), value.durationTicks(), 5,
            SpatialAudio.Priority.NORMAL));
        stopFootsteps();
        if (!spatial.play(clip, actor, source)) return false;
        lastFootstep = clip;
        return true;
    }

    public void stopFootsteps() {
        if (lastFootstep != null) {
            spatial.stop(lastFootstep);
            lastFootstep = null;
        }
    }

    public boolean bossWarning(long actor, Point source) {
        if (bossWarning == null) {
            var file = Gdx.files.classpath("audio/bus-check/boss-warning.wav");
            bossWarning = new SpatialAudio.Cue("boss-warning", Bus.COMBAT, Gdx.audio.newSound(file),
                27, 20, SpatialAudio.Priority.BOSS);
        }
        return spatial.play(bossWarning, actor, source);
    }

    private Sound cue(Bus bus) {
        return cues.computeIfAbsent(bus, key -> Gdx.audio.newSound(
            Gdx.files.classpath("audio/bus-check/" + key.name().toLowerCase(Locale.ROOT) + ".wav")));
    }

    public void interfaceCue(InterfaceCue cue, boolean trace) {
        var sound = interfaceSounds.computeIfAbsent(cue,
            id -> Gdx.audio.newSound(Gdx.files.classpath(id.file())));
        boolean played = buses.play(Bus.INTERFACE, sound, .46f) >= 0;
        if (trace) Gdx.app.log("Interface audio", cue + " ns=" + System.nanoTime() + " played=" + played);
    }

    public void preview(Bus bus) {
        stopPreview();
        previewBus = bus;
        previewId = buses.play(bus, cue(bus), .56f);
    }

    public void stopPreview() {
        if (previewId >= 0) buses.stopVoice(previewBus, cue(previewBus), previewId);
        previewId = -1;
        previewBus = null;
    }

    public float cinematicGain() { return buses.volume(Bus.AMBIENCE); }

    public long play(Bus bus) { return buses.play(bus, cue(bus), .8f); }

    @Override public void dispose() {
        // This probe and the mixer share the same lifetime. Stop before disposing cue assets.
        ability.dispose();
        spatial.clear();
        stopPreview();
        buses.stopAll();
        if (bossWarning != null) bossWarning.sound().dispose();
        cues.values().forEach(Sound::dispose);
        combat.values().forEach(cue -> cue.sound().dispose());
        combat.clear();
        footsteps.values().forEach(cue -> cue.sound().dispose());
        footsteps.clear();
        interfaceSounds.values().forEach(Sound::dispose);
        interfaceSounds.clear();
        cues.clear();
    }
}

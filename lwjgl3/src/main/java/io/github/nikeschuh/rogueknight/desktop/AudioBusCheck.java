package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.audio.AudioBuses;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.audio.AudioProbe;

/** Real OpenAL integration check. Run with --audio-smoke; normal gameplay does not audition cues. */
final class AudioBusCheck extends ApplicationAdapter {
    private final AudioBuses mixer = new AudioBuses();
    private AudioProbe probe;
    private long started;
    private int index;
    private final Bus[] order = {Bus.MUSIC, Bus.AMBIENCE, Bus.INTERFACE, Bus.COMBAT,
        Bus.INTERFACE, Bus.COMBAT, Bus.INTERFACE};

    @Override public void create() {
        probe = new AudioProbe(mixer);
        started = System.nanoTime();
    }

    @Override public void render() {
        ScreenUtils.clear(.06f, .05f, .06f, 1f);
        double t = (System.nanoTime() - started) / 1e9;
        if (index >= order.length) {
            if (t >= .30 + order.length * .65) Gdx.app.exit();
            return;
        }
        if (t < .25 + index * .65) return;

        if (index == 4) mixer.setMuted(Bus.INTERFACE, true);
        if (index == 6) {
            mixer.setMuted(Bus.INTERFACE, false);
            mixer.setGain(Bus.INTERFACE, .25f);
        }
        var bus = order[index++];
        long voice = probe.play(bus);
        if ((voice >= 0) == mixer.mix(bus).muted()) {
            throw new IllegalStateException("Audio device did not route " + bus + " with mix " + mixer.mix(bus));
        }
        Gdx.app.log("Audio buses", bus + " gain " + mixer.mix(bus).volume()
            + (voice >= 0 ? " played" : " muted"));
    }

    @Override public void dispose() { if (probe != null) probe.dispose(); }
}

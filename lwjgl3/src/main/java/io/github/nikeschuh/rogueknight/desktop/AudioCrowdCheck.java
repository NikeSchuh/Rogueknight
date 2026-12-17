package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.audio.AudioBuses;
import io.github.nikeschuh.rogueknight.audio.AudioProbe;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;

/** Sends actual crowded combat audio to OpenAL for waveform verification. */
final class AudioCrowdCheck extends ApplicationAdapter {
    private static final Point LISTENER = new Point(0, 0);
    private final AudioProbe probe = new AudioProbe(new AudioBuses());
    private long start;
    private int event;

    @Override public void create() { start = System.nanoTime(); }

    @Override public void render() {
        ScreenUtils.clear(.06f, .05f, .06f, 1f);
        long tick = (System.nanoTime() - start) * 60L / 1_000_000_000L;
        probe.spatialStep(tick, LISTENER);
        if (event == 0 && tick >= 15) {
            if (!probe.combatImpact(1, new Point(-12, 0))) throw new IllegalStateException("Near cue failed");
            event++;
        } else if (event == 1 && tick >= 54) {
            if (!probe.combatImpact(1, new Point(110, 0))) throw new IllegalStateException("Far cue failed");
            event++;
        } else if (event == 2 && tick >= 93) {
            int accepted = 0;
            for (int i = 0; i < 48; i++) if (probe.combatImpact(i, new Point(0, 0))) accepted++;
            if (accepted != 4 || probe.combatImpact(0, LISTENER)) throw new IllegalStateException("Crowd limit failed");
            Gdx.app.log("Spatial audio", "Crowd accepted " + accepted + "/48");
            event++;
        } else if (event == 3 && tick >= 101) {
            if (!probe.bossWarning(999, new Point(40, 0))) throw new IllegalStateException("Boss cue was dropped");
            if (probe.bossWarning(999, LISTENER)) throw new IllegalStateException("Repeat was not throttled");
            Gdx.app.log("Spatial audio", "Boss cue accepted with " + probe.activeSpatialVoices() + " active voices");
            event++;
        } else if (event == 4 && tick >= 150) Gdx.app.exit();
    }

    @Override public void dispose() { probe.dispose(); }
}

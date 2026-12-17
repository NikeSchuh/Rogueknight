package io.github.nikeschuh.rogueknight.cinematic;

import java.util.Objects;
import java.util.function.Consumer;

/** Deterministic timeline cursor; crossed cues play once even if a frame skips multiple ticks. */
public final class CutscenePlayer {
    private final CutsceneTimeline timeline;
    private int tick;
    private int nextAudio;
    private boolean started;

    public CutscenePlayer(CutsceneTimeline timeline) { this.timeline = Objects.requireNonNull(timeline); }

    public void start(Consumer<CutsceneTimeline.AudioCue> emit) {
        if (!started) {
            started = true;
            dispatchThrough(0, emit);
        }
    }

    public void advance(int ticks, Consumer<CutsceneTimeline.AudioCue> emit) {
        if (ticks < 0) throw new IllegalArgumentException("Cannot rewind playback");
        start(emit);
        tick = (int) Math.min((long) tick + ticks, timeline.durationTicks());
        dispatchThrough(tick, emit);
    }

    public void skip() {
        started = true;
        tick = timeline.durationTicks();
        nextAudio = timeline.audio().size();
    }

    public boolean finished() { return tick == timeline.durationTicks(); }
    public int tick() { return tick; }
    public CutsceneTimeline.View view() { return timeline.view(Math.min(tick, timeline.durationTicks() - 1)); }

    private void dispatchThrough(int through, Consumer<CutsceneTimeline.AudioCue> emit) {
        var audio = timeline.audio();
        while (nextAudio < audio.size() && audio.get(nextAudio).tick() <= through) {
            emit.accept(audio.get(nextAudio++));
        }
    }
}

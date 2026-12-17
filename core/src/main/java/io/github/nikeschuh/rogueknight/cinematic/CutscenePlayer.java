package io.github.nikeschuh.rogueknight.cinematic;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Deterministic timeline cursor; crossed cues play once even if a frame skips multiple ticks. */
public final class CutscenePlayer {
    private final CutsceneTimeline timeline;
    private final CutsceneEndState end;
    private int tick;
    private int nextAudio;
    private boolean started;
    private boolean paused;
    private boolean committed;
    private boolean committing;

    public CutscenePlayer(CutsceneTimeline timeline) {
        this.timeline = Objects.requireNonNull(timeline);
        end = new CutsceneEndState(timeline.id(), timeline.storyCue() == null ? List.of() : timeline.storyCue().endFlags());
    }

    public void start(Consumer<CutsceneTimeline.AudioCue> emit) {
        if (!started && !paused && !finished()) {
            started = true;
            dispatchThrough(0, emit);
        }
    }

    /** Passes elapsed simulation ticks, not a user advance command. */
    public void advance(int ticks, Consumer<CutsceneTimeline.AudioCue> emit) {
        if (ticks < 0) throw new IllegalArgumentException("Cannot rewind playback");
        if (paused || finished()) return;
        start(emit);
        tick = (int) Math.min((long) tick + ticks, timeline.durationTicks());
        dispatchThrough(tick, emit);
    }

    /** Jumps silently to the next authored beat, or to the common end if there are no more. */
    public void advanceBeat() {
        if (finished()) return;
        int target = timeline.durationTicks();
        for (int beat : timeline.advanceTicks()) {
            if (beat > tick) {
                target = beat;
                break;
            }
        }
        jump(target);
    }

    public void skip() { if (!finished()) jump(timeline.durationTicks()); }
    public void setPaused(boolean paused) { this.paused = paused; }
    public boolean paused() { return paused; }
    public boolean finished() { return tick == timeline.durationTicks(); }
    public int tick() { return tick; }
    public boolean reachedStoryCue() { return timeline.storyCue() != null && tick >= timeline.storyCue().tick(); }
    public CutsceneTimeline.View view() { return timeline.view(Math.min(tick, timeline.durationTicks() - 1)); }

    /** Signals the identical durable outcome once, after the final frame can be displayed. */
    public boolean commitEndState(Consumer<CutsceneEndState> commit) {
        if (!finished() || committed || committing) return false;
        committing = true;
        try {
            commit.accept(end);
            committed = true;
            return true;
        } finally {
            committing = false;
        }
    }

    private void jump(int target) {
        started = true;
        tick = target;
        var audio = timeline.audio();
        while (nextAudio < audio.size() && audio.get(nextAudio).tick() <= tick) nextAudio++;
    }

    private void dispatchThrough(int through, Consumer<CutsceneTimeline.AudioCue> emit) {
        var audio = timeline.audio();
        while (nextAudio < audio.size() && audio.get(nextAudio).tick() <= through) {
            emit.accept(audio.get(nextAudio++));
        }
    }
}

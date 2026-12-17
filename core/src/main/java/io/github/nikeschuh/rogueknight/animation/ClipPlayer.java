package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Simulation-side playback. Renderers only read the current frame index. */
public final class ClipPlayer {
    public record FrameEvent(int frameIndex, String name) {}

    private final AnimationClip clip;
    private int frameIndex;
    // Integer subdivisions allow both authored millisecond durations and exact 1/60 s ticks.
    private long timeInFrame;
    private boolean started;
    private boolean complete;

    public ClipPlayer(AnimationClip clip) {
        this.clip = Objects.requireNonNull(clip, "clip");
    }

    public int frameIndex() { return frameIndex; }

    /** Fraction of a one-shot still to play, independent of render cadence. */
    public float remainingFraction() {
        if (complete) return 0f;
        long remaining = -timeInFrame;
        long total = 0;
        for (int i = 0; i < clip.frames().size(); i++) {
            long length = clip.frames().get(i).durationMs() * (long) FixedStepClock.TICKS_PER_SECOND;
            total += length;
            if (i >= frameIndex) remaining += length;
        }
        return remaining / (float) total;
    }

    /** A one-shot completes after the last frame's full hold and keeps that frame visible. */
    public boolean complete() { return complete; }

    public List<FrameEvent> advanceTicks(int ticks) {
        return advance(ticks * 1000L);
    }

    public List<FrameEvent> advanceMillis(int millis) {
        return advance(millis * (long) FixedStepClock.TICKS_PER_SECOND);
    }

    /** Returns each crossed entry event in playback order, even between two rendered frames. */
    private List<FrameEvent> advance(long units) {
        if (units < 0) throw new IllegalArgumentException("Time cannot move backwards");
        if (units == 0 || complete) return List.of();

        List<FrameEvent> events = List.of();
        if (!started) {
            started = true;
            events = collectEvent(events);
        }

        while (units > 0) {
            long duration = clip.frames().get(frameIndex).durationMs() * (long) FixedStepClock.TICKS_PER_SECOND;
            long remaining = duration - timeInFrame;
            if (units < remaining) {
                timeInFrame += units;
                break;
            }
            units -= remaining;
            if (frameIndex == clip.frames().size() - 1) {
                if (!clip.looping()) {
                    complete = true;
                    break;
                }
                frameIndex = 0;
            } else {
                frameIndex++;
            }
            timeInFrame = 0;
            events = collectEvent(events);
        }
        return List.copyOf(events);
    }

    private List<FrameEvent> collectEvent(List<FrameEvent> events) {
        String name = clip.frames().get(frameIndex).event();
        if (name == null) return events;
        if (events.isEmpty()) events = new ArrayList<>();
        events.add(new FrameEvent(frameIndex, name));
        return events;
    }
}

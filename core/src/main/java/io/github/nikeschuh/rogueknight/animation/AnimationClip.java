package io.github.nikeschuh.rogueknight.animation;

import java.util.List;

/** Immutable playback order, in the same millisecond units as authored sprite metadata. */
public record AnimationClip(List<Frame> frames, boolean looping) {
    public AnimationClip {
        frames = List.copyOf(frames);
        if (frames.isEmpty()) throw new IllegalArgumentException("A clip needs at least one frame");
    }

    /** Event is optional; when present it fires upon entering this frame. */
    public record Frame(int durationMs, String event) {
        public Frame {
            if (durationMs <= 0) throw new IllegalArgumentException("A frame needs a positive duration");
            if (event != null && event.isBlank()) throw new IllegalArgumentException("A frame event cannot be blank");
        }

        public Frame(int durationMs) {
            this(durationMs, null);
        }
    }
}

package io.github.nikeschuh.rogueknight.animation;

import java.util.Map;

/** Fixed-tick player for facing-locked one-shot reactions. A fall holds its last frame. */
public final class ReactionPlayer {
    public enum Kind {
        DODGE(4), STAGGER(2), FALL(3);

        private final int frames;
        Kind(int frames) { this.frames = frames; }
        public int frames() { return frames; }
    }

    private final Map<Kind, ActorClipData> clips;
    private ClipPlayer playback;
    private Kind kind;
    private ActorFacing facing;

    public ReactionPlayer(Map<Kind, ActorClipData> clips) {
        this.clips = Map.copyOf(clips);
        for (var key : Kind.values()) {
            var data = this.clips.get(key);
            if (data == null || data.clip(ActorFacing.SOUTH).looping()) {
                throw new IllegalArgumentException("Expected a one-shot clip for " + key);
            }
        }
    }

    /** Hits can interrupt a dodge; falls can interrupt either other reaction. */
    public boolean start(Kind incoming, ActorFacing direction) {
        if (kind == Kind.FALL || kind == incoming || (active() && incoming == Kind.DODGE)) return false;
        kind = incoming;
        facing = direction;
        playback = new ClipPlayer(clips.get(kind).clip(facing));
        return true;
    }

    public void step() {
        if (active()) {
            playback.advanceTicks(1);
            if (playback.complete() && kind != Kind.FALL) reset();
        }
    }

    boolean finishedFall() { return kind == Kind.FALL && playback.complete(); }

    float remainingFraction() { return playback == null ? 0f : playback.remainingFraction(); }

    public boolean active() { return playback != null; }
    public Kind kind() { return kind; }
    public ActorFacing facing() { return facing; }
    public int frameIndex() { return playback.frameIndex(); }

    public void reset() {
        playback = null;
        kind = null;
    }
}

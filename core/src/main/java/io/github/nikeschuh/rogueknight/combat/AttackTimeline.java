package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.animation.AnimationClip;
import io.github.nikeschuh.rogueknight.animation.AnimationClip.Frame;
import io.github.nikeschuh.rogueknight.animation.ClipPlayer;

import java.util.List;

/** Tracks one tell, strike, and recovery sequence in simulation time. */
public final class AttackTimeline {
    public enum Phase {
        TELL, STRIKE, RECOVER, COMPLETE
    }

    private final ClipPlayer player;

    public AttackTimeline(int tellMs, int strikeMs, int recoverMs) {
        player = new ClipPlayer(new AnimationClip(
            List.of(new Frame(tellMs), new Frame(strikeMs, "strike"), new Frame(recoverMs)), false));
    }

    /** Returns true once, when this step enters or crosses the strike frame. */
    public boolean advance(int deltaMs) {
        return !player.advanceMillis(deltaMs).isEmpty();
    }

    public boolean advanceTick() {
        return !player.advanceTicks(1).isEmpty();
    }

    public Phase phase() {
        if (player.complete()) return Phase.COMPLETE;
        return switch (player.frameIndex()) {
            case 0 -> Phase.TELL;
            case 1 -> Phase.STRIKE;
            case 2 -> Phase.RECOVER;
            default -> throw new IllegalStateException("Unknown attack frame " + player.frameIndex());
        };
    }
}

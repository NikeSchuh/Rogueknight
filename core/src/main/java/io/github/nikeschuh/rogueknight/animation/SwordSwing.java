package io.github.nikeschuh.rogueknight.animation;

import java.util.Optional;

/** A single facing-locked slash. Reports contact without requiring a draw or applying damage. */
public final class SwordSwing {
    public static final String CONTACT_EVENT = "blade-contact";

    public record Contact(ActorFacing facing, ActorClipData.Point hand, ActorClipData.Point blade) {}

    private final ActorClipData clip;
    private ActorFacing facing;
    private ClipPlayer playback;
    private boolean queued;

    public SwordSwing(ActorClipData clip) {
        this.clip = clip;
    }

    /** Holds one input edge until a simulation tick; ignores presses during a swing. */
    public boolean queue() {
        if (queued || active()) return false;
        queued = true;
        return true;
    }

    public void clearQueued() { queued = false; }

    public Optional<Contact> step(ActorFacing direction) {
        if (queued) {
            clearQueued();
            start(direction);
        }
        return step();
    }

    boolean start(ActorFacing direction) {
        if (active()) return false;
        facing = direction;
        playback = new ClipPlayer(clip.clip(facing));
        return true;
    }

    Optional<Contact> step() {
        if (playback == null) return Optional.empty();
        var events = playback.advanceTicks(1);
        if (playback.complete()) playback = null;
        return events.stream()
            .filter(event -> CONTACT_EVENT.equals(event.name()))
            .findFirst()
            .map(event -> new Contact(facing, clip.anchor(facing, event.frameIndex(), "weapon"),
                clip.anchor(facing, event.frameIndex(), "bladeContact")));
    }

    public boolean active() { return playback != null; }
    public ActorFacing facing() { return facing; }
    public int frameIndex() { return playback.frameIndex(); }
    public void cancel() {
        clearQueued();
        playback = null;
    }
}

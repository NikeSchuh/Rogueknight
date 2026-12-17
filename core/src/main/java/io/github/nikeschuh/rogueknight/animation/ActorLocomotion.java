package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.simulation.WalkDirection;

/** Chooses Rowan's facing and locomotion clip in simulation time, independent of drawing. */
public final class ActorLocomotion {
    public static final String FOOTFALL = "footfall";

    public record Pose(ActorFacing facing, boolean moving, int index) {}

    private final ActorClipData idle;
    private final ActorClipData travel;
    private ActorFacing facing = ActorFacing.SOUTH;
    private boolean moving;
    private boolean footfall;
    private ClipPlayer playback;

    public ActorLocomotion(ActorClipData idle, ActorClipData travel) {
        this.idle = idle;
        this.travel = travel;
        resetIdle(ActorFacing.SOUTH);
    }

    public void resetIdle(ActorFacing direction) {
        facing = direction;
        moving = false;
        footfall = false;
        playback = new ClipPlayer(idle.clip(facing));
    }

    public void step(WalkDirection direction, boolean moved) {
        var next = facing.face(direction);
        if (facing != next || moved != moving) {
            facing = next;
            moving = moved;
            playback = new ClipPlayer((moving ? travel : idle).clip(facing));
        }
        var events = playback.advanceTicks(1);
        footfall = moving && events.stream().anyMatch(event -> FOOTFALL.equals(event.name()));
    }

    public boolean footfall() { return footfall; }

    public Pose pose() { return new Pose(facing, moving, playback.frameIndex()); }
}

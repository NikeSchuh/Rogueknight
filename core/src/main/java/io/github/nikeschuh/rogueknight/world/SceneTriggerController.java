package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static io.github.nikeschuh.rogueknight.world.MapSceneTriggers.Trigger;

/** Owns the current scene lease. Completion and skip save a receipt; cancel or failure re-arm only after leaving. */
public final class SceneTriggerController {
    public enum Exit { COMPLETE, SKIP, CANCEL, ERROR }

    private List<Trigger> triggers = List.of();
    private final Set<Trigger> occupied = new HashSet<>();
    public record Lease(Trigger trigger) {}
    private Lease active;

    public void enterRoom(List<Trigger> triggers) {
        if (active != null) throw new IllegalStateException("Release the scene before changing rooms");
        this.triggers = List.copyOf(triggers);
        occupied.clear();
    }

    /** Overlapping authored rectangles use map order. A held position cannot open a second scene. */
    public Optional<Lease> poll(double x, double y, RunProgress progress) {
        if (active != null) return Optional.empty();
        for (var trigger : triggers) {
            if (!trigger.contains(x, y)) occupied.remove(trigger);
            else if (occupied.add(trigger) && active == null && !progress.flag(trigger.receipt())) active = new Lease(trigger);
        }
        return Optional.ofNullable(active);
    }

    public boolean active() { return active != null; }

    /** Ownership is released even when recording the receipt fails. Stale callbacks cannot complete another trigger. */
    public boolean exit(Lease lease, Exit exit, RunProgress progress, Runnable release) {
        Objects.requireNonNull(exit);
        Objects.requireNonNull(release);
        if (lease == null || lease != active) return false;
        active = null;
        try {
            if (exit == Exit.COMPLETE || exit == Exit.SKIP) progress.dialogueFlag(lease.trigger().receipt(), true);
        } finally {
            release.run();
        }
        return true;
    }
}

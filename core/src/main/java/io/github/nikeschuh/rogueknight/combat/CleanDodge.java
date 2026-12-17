package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import java.util.List;

/** Recognizes one real dodge through a sweep; a whiff or a later hit does not count. */
public final class CleanDodge {
    private boolean avoided;
    private boolean hit;

    public void beginSweep() {
        avoided = false;
        hit = false;
    }

    /** Called only on an active sweep tick, using the same footprint and target as damage. */
    public void sample(GroundFootprint.Wedge sweep, Target player, List<Hit> hits) {
        avoided |= player.health().current() > 0 && player.invulnerable().getAsBoolean()
            && sweep.reaches(player.hurtbox());
        hit |= hits.stream().anyMatch(impact -> impact.targetId() == player.id() && impact.healthLost() > 0);
    }

    public boolean finishSweep() {
        boolean clean = avoided && !hit;
        beginSweep();
        return clean;
    }
}

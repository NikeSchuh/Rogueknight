package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Objects;

/** Authored action contract. Timings are fixed simulation ticks; angles are half-widths. */
public record AbilityData(ContentId id, String name, Cost cost, Targeting targeting, Profile damage,
                          ContentId actionClip, Timing timing, int cooldownTicks) {
    public AbilityData {
        Objects.requireNonNull(id, "ability ID");
        if (!id.value().contains(":ability/")) throw new IllegalArgumentException("id must use namespace:ability/...");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("ability name cannot be blank");
        Objects.requireNonNull(cost, "cost");
        Objects.requireNonNull(targeting, "targeting");
        Objects.requireNonNull(damage, "damage");
        Objects.requireNonNull(actionClip, "action clip");
        if (!actionClip.value().contains(":clip/")) throw new IllegalArgumentException("actionClip must use namespace:clip/...");
        Objects.requireNonNull(timing, "timing");
        if (cooldownTicks < total(timing)) {
            throw new IllegalArgumentException("cooldownTicks is start-to-start and cannot be shorter than the action");
        }
    }

    public int totalTicks() { return total(timing); }

    private static int total(Timing timing) {
        return timing.startupTicks() + timing.activeTicks() + timing.recoveryTicks();
    }

    public enum TargetMode { SELF, AIM_ARC, AIM_LINE, TARGET_POINT }

    /** Range is measured in world pixels; only arcs specify a nonzero half-angle. */
    public record Targeting(TargetMode mode, double range, double halfAngleDegrees) {
        public Targeting {
            Objects.requireNonNull(mode, "target mode");
            if (!Double.isFinite(range) || !Double.isFinite(halfAngleDegrees)) {
                throw new IllegalArgumentException("targeting range and angle must be finite");
            }
            if (mode == TargetMode.SELF ? range != 0 : range <= 0) {
                throw new IllegalArgumentException("targeting range must be zero for SELF and positive otherwise");
            }
            if (mode == TargetMode.AIM_ARC ? !(halfAngleDegrees > 0 && halfAngleDegrees <= 90) : halfAngleDegrees != 0) {
                throw new IllegalArgumentException("targeting halfAngleDegrees must be in (0, 90] for AIM_ARC and zero otherwise");
            }
        }
    }
}

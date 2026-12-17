package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Frame-independent hit resolution. An actor ID identifies the target across all of its hurtboxes. */
public final class HitDetection {
    public record Bounds(double left, double bottom, double width, double height) {
        public Bounds {
            if (!Double.isFinite(left) || !Double.isFinite(bottom) || !(width > 0) || !(height > 0)
                || !Double.isFinite(left + width) || !Double.isFinite(bottom + height)) {
                throw new IllegalArgumentException("Hit bounds must be finite with positive dimensions");
            }
        }

        public boolean overlaps(Bounds other) {
            return left < other.left + other.width && left + width > other.left
                && bottom < other.bottom + other.height && bottom + height > other.bottom;
        }
    }

    /** Stable runtime actor ID, faction and offensive stats for this scan. */
    public record Attacker(long id, Faction faction, CombatAttributes.Values attributes) {
        public Attacker {
            Objects.requireNonNull(faction, "attacker faction");
            Objects.requireNonNull(attributes, "attacker attributes");
        }
    }

    /** A world-space hurtbox and its owner's current health and defense. Multiple boxes may share one ID. */
    public record Target(long id, Faction faction, Bounds hurtbox, ResourcePool health, Defense defense,
                         BooleanSupplier invulnerable, Consumer<DamageResult> onDamage) {
        public Target(long id, Faction faction, Bounds hurtbox, ResourcePool health, Defense defense,
                      BooleanSupplier invulnerable) {
            this(id, faction, hurtbox, health, defense, invulnerable, ignored -> {});
        }
        public Target(long id, Faction faction, Bounds hurtbox, ResourcePool health, Defense defense) {
            this(id, faction, hurtbox, health, defense, () -> false);
        }

        public Target {
            Objects.requireNonNull(faction, "target faction");
            Objects.requireNonNull(hurtbox, "hurtbox");
            Objects.requireNonNull(health, "target health");
            Objects.requireNonNull(defense, "target defense");
            Objects.requireNonNull(invulnerable, "target protection");
            Objects.requireNonNull(onDamage, "damage listener");
        }
    }

    public record Hit(long targetId, DamageFormula.Channel channel, int healthLost, boolean defeated) {
        public Hit(long targetId, DamageFormula.Channel channel, int healthLost) {
            this(targetId, channel, healthLost, false);
        }
    }

    public record DamageResult(DamageFormula.Breakdown breakdown, Hit hit) {}

    private HitDetection() {}

    /** Scan every active tick; the attack owns the ledger so overlaps and duplicate boxes cannot repeat hits. */
    public static List<Hit> resolve(AttackState attack, Attacker attacker, Profile profile,
                                    Bounds hitbox, Iterable<Target> targets) {
        return resolve(attack, attacker, profile, hitbox::overlaps, targets);
    }

    public static List<Hit> resolveArc(AttackState attack, Attacker attacker, Profile profile,
                                       SwordArc arc, Iterable<Bounds> solids, Iterable<Target> targets) {
        return resolve(attack, attacker, profile, box -> arc.reaches(box, solids), targets);
    }

    public static List<Hit> resolveGround(AttackState attack, Attacker attacker, Profile profile,
                                          GroundFootprint footprint, Iterable<Target> targets) {
        return resolve(attack, attacker, profile, footprint::reaches, targets);
    }

    private static List<Hit> resolve(AttackState attack, Attacker attacker, Profile profile,
                                     Predicate<Bounds> overlaps, Iterable<Target> targets) {
        if (attack.phase() != AttackState.Phase.ACTIVE) return List.of();
        var hits = new ArrayList<Hit>();
        for (var target : targets) {
            if (!eligible(attacker, target) || !overlaps.test(target.hurtbox()) || attack.hasHit(target.id())) {
                continue;
            }
            var breakdown = DamageFormula.breakdown(profile, attacker.attributes(), target.defense());
            if (breakdown.damage() > 0 && attack.claimHit(target.id())) hits.add(applyDamage(target, breakdown));
        }
        return List.copyOf(hits);
    }

    static boolean eligible(Attacker attacker, Target target) {
        return target.id() != attacker.id() && attacker.faction().hostileTo(target.faction())
            && target.health().current() > 0 && !target.invulnerable().getAsBoolean();
    }

    static Hit applyDamage(Target target, DamageFormula.Breakdown breakdown) {
        int lost = target.health().drain(breakdown.damage());
        var hit = new Hit(target.id(), breakdown.channel(), lost, target.health().current() == 0);
        target.onDamage().accept(new DamageResult(breakdown, hit));
        return hit;
    }
}

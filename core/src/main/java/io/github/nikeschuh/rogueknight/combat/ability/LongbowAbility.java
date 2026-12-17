package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Payment;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Fixed-tick draw state. The input owner cancels the draw when interrupted or when leaving the room. */
public final class LongbowAbility {
    public static final Cost COST = new Cost(0, 14);
    public static final double BASE_DAMAGE = 6.0;
    public static final double AGILITY_COEFFICIENT = 1.0;
    public static final double MAX_CHARGE_BONUS = 6.0;
    public static final int MAX_CHARGE_TICKS = 30;
    public static final int SHOT_SPEED = 8;
    public static final int RANGE = 240;
    private static final double ARROW_HALF_WIDTH = 0.5;
    private static final Map<Attribute, Double> SCALING = Map.of(Attribute.AGILITY, AGILITY_COEFFICIENT);

    private boolean charging;
    private int chargeTicks;

    /** Only starts on a fresh press while affordable; repeating the press will not restart the draw. */
    public boolean begin(CombatResources resources) {
        if (charging || resources.quote(COST) != Payment.PAID) return false;
        charging = true;
        chargeTicks = 0;
        return true;
    }

    /** Advance once per simulation tick while the draw owns the action. */
    public void step() {
        if (charging && chargeTicks < MAX_CHARGE_TICKS) chargeTicks++;
    }

    public boolean charging() { return charging; }
    public int chargeTicks() { return chargeTicks; }

    /** Drops all charge with no cost. Release after cancellation does nothing. */
    public void cancel() {
        charging = false;
        chargeTicks = 0;
    }

    /** Release once, rechecking affordability and using aim and attributes at the instant of release. */
    public Optional<CombatProjectile> release(CombatResources resources, Attacker shooter, Point origin,
                                               Direction direction) {
        if (!charging) return Optional.empty();
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(shooter, "shooter");
        Objects.requireNonNull(origin, "arrow origin");
        Objects.requireNonNull(direction, "arrow direction");
        int heldTicks = chargeTicks;
        cancel();
        if (resources.tryPay(COST) != Payment.PAID) return Optional.empty();

        int fullDrawTicks = DerivedCombatStats.from(shooter.attributes()).bowDrawTicks();
        double bonus = MAX_CHARGE_BONUS * Math.min(1.0, heldTicks / (double) fullDrawTicks);
        var profile = new Profile(BASE_DAMAGE + bonus, SCALING);
        return Optional.of(new CombatProjectile(origin, direction, SHOT_SPEED, ARROW_HALF_WIDTH,
            RANGE / SHOT_SPEED, shooter, profile));
    }
}

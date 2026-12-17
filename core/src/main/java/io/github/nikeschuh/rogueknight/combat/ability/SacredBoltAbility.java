package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Payment;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityData.TargetMode;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityData.Targeting;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Map;
import java.util.Optional;

/** A prepaid, non-piercing sacred cast released on the animation's focus-ready frame. */
public final class SacredBoltAbility {
    public static final String RELEASE_EVENT = "focus-ready";

    private static final double SPEED = 6;
    private static final double HALF_WIDTH = 1;
    private static final int LIFETIME_TICKS = 24;

    public static final AbilityData DATA = new AbilityData(new ContentId("rogueknight:ability/sacred-bolt"),
        "Sacred Bolt", new Cost(12, 0), new Targeting(TargetMode.AIM_LINE, SPEED * LIFETIME_TICKS, 0),
        new Profile(Channel.SACRED, 9, Map.of(Attribute.FAITH, 1.4)),
        new ContentId("rogueknight:clip/rowan-focus-cast"), Timing.fromMillis(140, 120, 160), 36);

    public record Start(Payment payment, Optional<PreparedCast> cast) {}

    /** A paid cast is single-use, even if its release frame is reported twice. */
    public static final class PreparedCast {
        private boolean released;

        private PreparedCast() {}

        public Optional<CombatProjectile> release(Point origin, Direction aim, Attacker attacker) {
            if (released) return Optional.empty();
            var projectile = new CombatProjectile(origin, aim, SPEED, HALF_WIDTH, LIFETIME_TICKS, attacker, DATA.damage());
            released = true;
            return Optional.of(projectile);
        }
    }

    private SacredBoltAbility() {}

    /** Call after validating the player's action lock; reject insufficient focus before animation. */
    public static Start begin(CombatResources resources) {
        var payment = resources.tryPay(DATA.cost());
        return new Start(payment, payment == Payment.PAID ? Optional.of(new PreparedCast()) : Optional.empty());
    }
}

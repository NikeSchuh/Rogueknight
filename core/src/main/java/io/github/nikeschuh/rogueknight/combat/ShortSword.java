package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.ability.AbilityCatalog;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityData;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;

/** Rowan's prototype short sword, in world pixels and whole damage points. */
public final class ShortSword {
    private static final AbilityData ABILITY = AbilityCatalog.loadBundled()
        .require(new ContentId("rogueknight:ability/short-sword"));
    public static final double REACH = ABILITY.targeting().range();
    public static final double HALF_ANGLE = Math.toRadians(ABILITY.targeting().halfAngleDegrees());
    public static final Profile DAMAGE = ABILITY.damage();

    public static CombatResources.Cost cost() { return ABILITY.cost(); }

    private ShortSword() {}

    public static SwordArc arc(double x, double y, SwordArc.Direction direction) {
        return new SwordArc(x, y, direction, REACH, HALF_ANGLE);
    }
}

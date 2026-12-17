package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;

import java.util.Map;

/** Rowan's prototype short sword, in world pixels and whole damage points. */
public final class ShortSword {
    public static final double REACH = 36;
    public static final double HALF_ANGLE = Math.toRadians(55);
    public static final Profile DAMAGE = new Profile(10, Map.of(Attribute.VITALITY, 0.6, Attribute.AGILITY, 0.8));

    private ShortSword() {}

    public static SwordArc arc(double x, double y, SwordArc.Direction direction) {
        return new SwordArc(x, y, direction, REACH, HALF_ANGLE);
    }
}

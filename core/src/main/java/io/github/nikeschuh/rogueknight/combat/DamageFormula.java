package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Pure damage calculation for a landed hit. Collision, immunity, and health are handled by the caller. */
public final class DamageFormula {
    public static final double MAX_ARMOR_REDUCTION = 0.75;
    public static final int MIN_DAMAGE = 1;

    private static final double ARMOR_SCALE = 100.0;
    private static final int MIN_CHANNEL_RESISTANCE = -100;
    private static final int MAX_CHANNEL_RESISTANCE = 75;

    public enum Channel { PHYSICAL, FIRE, FROST, SACRED }
    private static final Attribute[] ATTRIBUTES = Attribute.values();

    /** Coefficients multiply effective attribute points. Unlisted attributes contribute zero. */
    public record Profile(Channel channel, double base, Map<Attribute, Double> coefficients) {
        public Profile {
            Objects.requireNonNull(channel, "damage channel");
            requireNonnegativeFinite(base, "Base damage");
            coefficients = Map.copyOf(coefficients);
            coefficients.forEach((attribute, coefficient) ->
                requireNonnegativeFinite(coefficient, "Coefficient for " + attribute));
        }

        public Profile(double base, Map<Attribute, Double> coefficients) {
            this(Channel.PHYSICAL, base, coefficients);
        }
    }

    /** Signed percentages: positive resists the channel; negative is vulnerable to it. */
    public record Defense(int armor, Map<Channel, Integer> resistancePercent) {
        public Defense {
            requireNonnegativeArmor(armor);
            resistancePercent = Map.copyOf(resistancePercent);
            resistancePercent.forEach((channel, percent) -> {
                if (percent < MIN_CHANNEL_RESISTANCE || percent > MAX_CHANNEL_RESISTANCE) {
                    throw new IllegalArgumentException(channel + " resistance must be between -100 and 75 percent");
                }
            });
        }

        public int resistanceFor(Channel channel) { return resistancePercent.getOrDefault(channel, 0); }
    }

    public record Breakdown(Channel channel, double base, Map<Attribute, Double> scaling, double raw,
                            double armorReduction, int resistancePercent, int damage) {
        public Breakdown {
            scaling = Map.copyOf(scaling);
        }
    }

    private DamageFormula() {}

    public static double armorReduction(int armor) {
        requireNonnegativeArmor(armor);
        return Math.min(MAX_ARMOR_REDUCTION, armor / (ARMOR_SCALE + armor));
    }

    public static int resolve(Profile profile, Values attacker, int armor) {
        return resolve(profile, attacker, new Defense(armor, Map.of()));
    }

    public static int resolve(Profile profile, Values attacker, Defense defense) {
        return breakdown(profile, attacker, defense).damage();
    }

    /** The authoritative calculation, including the values used by the training readout. */
    public static Breakdown breakdown(Profile profile, Values attacker, Defense defense) {
        Objects.requireNonNull(profile, "damage profile");
        Objects.requireNonNull(attacker, "attacker attributes");
        Objects.requireNonNull(defense, "target defense");
        double raw = profile.base();
        var scaling = new EnumMap<Attribute, Double>(Attribute.class);
        for (var attribute : ATTRIBUTES) {
            double amount = attacker.value(attribute) * profile.coefficients().getOrDefault(attribute, 0.0);
            if (amount > 0) scaling.put(attribute, amount);
            raw += amount;
        }
        double armor = profile.channel() == Channel.PHYSICAL ? armorReduction(defense.armor()) : 0;
        int resistance = defense.resistanceFor(profile.channel());
        long mitigated = Math.round(raw * ((1.0 - armor) * (1.0 - resistance / 100.0)));
        int damage = raw == 0 ? 0 : (int) Math.max(MIN_DAMAGE, Math.min(Integer.MAX_VALUE, mitigated));
        return new Breakdown(profile.channel(), profile.base(), scaling, raw, armor, resistance, damage);
    }

    private static void requireNonnegativeArmor(int armor) {
        if (armor < 0) throw new IllegalArgumentException("Armor must be nonnegative");
    }

    private static void requireNonnegativeFinite(double value, String name) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(name + " must be finite and nonnegative");
        }
    }
}

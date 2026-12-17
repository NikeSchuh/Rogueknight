package io.github.nikeschuh.rogueknight.equipment;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable authored or resolved item properties. Scalar damage uses the existing combat profile. */
public record ItemProperties(String name, Rarity rarity, int level, Slot slot,
                             Map<Attribute, Integer> requirements, Optional<Profile> damage,
                             Map<Attribute, Integer> bonuses) {
    public enum Rarity { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY }
    public enum Slot { MAIN_HAND, OFF_HAND, HEAD, CHEST, HANDS, LEGS, FEET, ACCESSORY, RING }

    public ItemProperties(String name, Rarity rarity, int level, Slot slot,
                          Map<Attribute, Integer> requirements, Optional<Profile> damage) {
        this(name, rarity, level, slot, requirements, damage, Map.of());
    }

    public ItemProperties {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("item name must not be blank");
        Objects.requireNonNull(rarity, "rarity");
        if (level < 1) throw new IllegalArgumentException("level must be positive");
        Objects.requireNonNull(slot, "slot");
        requirements = Map.copyOf(requirements);
        for (var entry : requirements.entrySet()) {
            if (entry.getValue() < 0) throw new IllegalArgumentException("negative requirement for " + entry.getKey());
        }
        Objects.requireNonNull(damage, "damage");
        bonuses = Map.copyOf(bonuses);
        for (var entry : bonuses.entrySet()) {
            if (entry.getValue() < 0) throw new IllegalArgumentException("negative bonus for " + entry.getKey());
        }
    }

    /** Item level describes the item. Eligibility is determined by the listed attribute requirements. */
    public boolean meetsRequirements(Values attributes) {
        Objects.requireNonNull(attributes, "attributes");
        return requirements.entrySet().stream().allMatch(entry -> attributes.value(entry.getKey()) >= entry.getValue());
    }
}

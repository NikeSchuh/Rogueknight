package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Actor-owned base attributes and their current equipment/passive contributions. */
public final class CombatAttributes {
    public enum Attribute { VITALITY, AGILITY, FAITH, TECH }
    public enum SourceKind { EQUIPMENT, PASSIVE }

    /** Equipment uses an occupied slot ID; passives use the learned passive's stable ID. */
    public record Source(SourceKind kind, ContentId id) {
        public Source {
            Objects.requireNonNull(kind, "source kind");
            Objects.requireNonNull(id, "source ID");
        }
    }

    /** An immutable base or effective snapshot, in whole points. */
    public record Values(int vitality, int agility, int faith, int tech) {
        public Values {
            if (vitality < 0 || agility < 0 || faith < 0 || tech < 0) {
                throw new IllegalArgumentException("Attribute values must be nonnegative");
            }
        }

        public int value(Attribute attribute) {
            return switch (attribute) {
                case VITALITY -> vitality;
                case AGILITY -> agility;
                case FAITH -> faith;
                case TECH -> tech;
            };
        }
    }

    public static final Values ROWAN_BASE = new Values(10, 10, 10, 10);

    private final Values base;
    private final Map<Source, Map<Attribute, Integer>> modifiers = new HashMap<>();

    public CombatAttributes(Values base) {
        this.base = Objects.requireNonNull(base, "base values");
    }

    public static CombatAttributes forRowan() { return new CombatAttributes(ROWAN_BASE); }

    public Values base() { return base; }

    /** Upserts the entire signed, additive bundle for this source; it does not stack with itself. */
    public void put(Source source, Map<Attribute, Integer> bonuses) {
        modifiers.put(Objects.requireNonNull(source, "source"), Map.copyOf(bonuses));
    }

    /** Idempotent removal: false if this source was never applied or has already been removed. */
    public boolean remove(Source source) {
        return modifiers.remove(Objects.requireNonNull(source, "source")) != null;
    }

    public int value(Attribute attribute) {
        long total = rawValueExcluding(attribute, Set.of());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, total));
    }

    /** Sum before clamping, so projected modifiers use exactly the same math as the final stats. */
    public long rawValueExcluding(Attribute attribute, Set<Source> excluded) {
        long total = base.value(attribute);
        for (var entry : modifiers.entrySet()) {
            if (!excluded.contains(entry.getKey())) total += entry.getValue().getOrDefault(attribute, 0);
        }
        return total;
    }

    public Values effective() {
        return new Values(value(Attribute.VITALITY), value(Attribute.AGILITY),
            value(Attribute.FAITH), value(Attribute.TECH));
    }
}

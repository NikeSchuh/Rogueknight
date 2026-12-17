package io.github.nikeschuh.rogueknight.equipment.slots;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Resolve gear from intrinsic stats outward; self-qualification and closed dependency cycles never count. */
public final class EquipmentLoadout {
    private static final Map<EquipmentSlot, Source> SOURCES = Stream.of(EquipmentSlot.values())
        .collect(Collectors.toUnmodifiableMap(slot -> slot, slot -> new Source(SourceKind.EQUIPMENT, slot.id())));
    private static final Set<Source> GEAR_SOURCES = Set.copyOf(SOURCES.values());

    private EquipmentLoadout() {}

    /** Callers take one immutable stat snapshot before evaluating an equipment transaction. */
    public record Baseline(long vitality, long agility, long faith, long tech) {
        public Baseline(Values values) {
            this(values.vitality(), values.agility(), values.faith(), values.tech());
        }

        public long value(Attribute attribute) {
            return switch (attribute) {
                case VITALITY -> vitality;
                case AGILITY -> agility;
                case FAITH -> faith;
                case TECH -> tech;
            };
        }
    }

    public static Baseline intrinsic(CombatAttributes attributes) {
        ToLongFunction<Attribute> raw = a -> attributes.rawValueExcluding(a, GEAR_SOURCES);
        return new Baseline(raw.applyAsLong(Attribute.VITALITY), raw.applyAsLong(Attribute.AGILITY),
            raw.applyAsLong(Attribute.FAITH), raw.applyAsLong(Attribute.TECH));
    }

    /** Monotone equipment bonuses permit bootstrapping from known valid items only. */
    public static Set<EquipmentSlot> supported(Map<EquipmentSlot, ItemInstance> equipped, Baseline intrinsic) {
        var admitted = EnumSet.noneOf(EquipmentSlot.class);
        var points = new EnumMap<Attribute, Long>(Attribute.class);
        for (var attribute : Attribute.values()) points.put(attribute, (long) intrinsic.value(attribute));

        boolean grew;
        do {
            grew = false;
            for (var slot : EquipmentSlot.values()) {
                var item = equipped.get(slot);
                if (item == null || admitted.contains(slot)) continue;
                if (item.properties().requirements().entrySet().stream()
                        .allMatch(requirement -> Math.max(0L, points.get(requirement.getKey())) >= requirement.getValue())) {
                    admitted.add(slot);
                    item.properties().bonuses().forEach((attribute, bonus) -> points.merge(attribute, (long) bonus, Long::sum));
                    grew = true;
                }
            }
        } while (grew);
        return Set.copyOf(admitted);
    }

    /** Apply exactly the currently supported gear, leaving passives and external source IDs untouched. */
    public static void apply(CombatAttributes attributes, Map<EquipmentSlot, ItemInstance> equipped) {
        var admitted = supported(equipped, intrinsic(attributes));
        for (var slot : EquipmentSlot.values()) {
            var source = SOURCES.get(slot);
            if (!admitted.contains(slot) || equipped.get(slot).properties().bonuses().isEmpty()) {
                attributes.remove(source);
            } else {
                attributes.put(source, equipped.get(slot).properties().bonuses());
            }
        }
    }
}

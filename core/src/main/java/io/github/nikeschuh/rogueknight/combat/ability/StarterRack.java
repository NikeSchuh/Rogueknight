package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;

import java.util.ArrayList;
import java.util.Objects;

/** The practice rack lends use of a tool through a quick slot, without an inventory grant. */
public final class StarterRack {
    public static final String PROP_ID = "starter-rack";

    public enum Tool {
        SWORD("Practice Sword", "A short sweeping cut.", Ability.SWORD),
        BOW("Practice Bow", "Hold to draw; release to shoot.", Ability.LONG_BOW),
        FOCUS("Practice Focus", "Cast a sacred bolt with focus.", Ability.SACRED_BOLT),
        KIT("Spring Kit", "Place a snare at the cursor.", Ability.SPRING_SNARE);

        private final String label;
        private final String hint;
        private final Ability ability;

        Tool(String label, String hint, Ability ability) {
            this.label = label;
            this.hint = hint;
            this.ability = ability;
        }

        public String label() { return label; }
        public String hint() { return hint; }
        public Ability ability() { return ability; }
    }

    private StarterRack() {}

    public static AbilityLoadout equip(AbilityLoadout current, int slot, Tool tool) {
        var ability = Objects.requireNonNull(tool, "tool").ability();
        if (current.at(slot) == ability) return current;
        var slots = new ArrayList<>(current.slots());
        slots.set(slot, ability);
        return new AbilityLoadout(slots);
    }
}

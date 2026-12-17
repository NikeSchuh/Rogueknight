package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;

import java.util.ArrayList;
import java.util.List;

/** Only actions Rowan can use today. Slots are ordered, immutable and run-owned. */
public record AbilityLoadout(List<Ability> slots) {
    public static final List<Control> QUICK_KEYS = List.of(Control.QUICK_ONE, Control.QUICK_TWO, Control.QUICK_THREE);
    public static final int SIZE = 3;
    public static final AbilityLoadout DEFAULT = new AbilityLoadout(List.of(Ability.SWORD, Ability.DODGE, Ability.FLASK));

    public enum Ability {
        EMPTY("empty", "Empty", null), SWORD("rogueknight:ability/short-sword", "Short Sword", Action.ATTACK),
        DODGE("rogueknight:ability/dodge", "Dodge", Action.DODGE),
        FLASK("rogueknight:ability/healing-flask", "Healing Flask", Action.HEAL),
        LONG_BOW("rogueknight:ability/longbow", "Longbow", Action.LONG_BOW),
        SACRED_BOLT("rogueknight:ability/sacred-bolt", "Sacred Bolt", Action.SACRED_BOLT),
        SPRING_SNARE("rogueknight:ability/spring-snare", "Spring Snare", Action.SPRING_SNARE);
        private final String id;
        private final String label;
        private final Action action;

        Ability(String id, String label, Action action) {
            this.id = id;
            this.label = label;
            this.action = action;
        }

        public String id() { return id; }
        public String label() { return label; }
        public Action action() { return action; }

        public static Ability byId(String id) {
            for (var value : values()) if (value.id.equals(id)) return value;
            throw new IllegalArgumentException("Unknown ability assignment: " + id);
        }
    }

    public AbilityLoadout {
        slots = List.copyOf(slots);
        if (slots.size() != SIZE) throw new IllegalArgumentException("Expected " + SIZE + " quick slots");
    }

    public Ability at(int slot) { return slots.get(slot); }

    public AbilityLoadout cycle(int slot, int direction) {
        var next = new ArrayList<>(slots);
        var choices = Ability.values();
        next.set(slot, choices[Math.floorMod(at(slot).ordinal() + Integer.signum(direction), choices.length)]);
        return new AbilityLoadout(next);
    }
}

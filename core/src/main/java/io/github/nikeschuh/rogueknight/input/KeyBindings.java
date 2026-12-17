package io.github.nikeschuh.rogueknight.input;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.Preferences;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.function.ToIntFunction;

public final class KeyBindings {
    public enum Control {
        UP(Action.WALK_UP, "Walk up", Keys.W),
        DOWN(Action.WALK_DOWN, "Walk down", Keys.S),
        LEFT(Action.WALK_LEFT, "Walk left", Keys.A),
        RIGHT(Action.WALK_RIGHT, "Walk right", Keys.D),
        INTERACT(Action.INTERACT, "Interact", Keys.E),
        ATTACK(Action.ATTACK, "Attack", Keys.J),
        DODGE(Action.DODGE, "Dodge", Keys.SPACE),
        HEAL(Action.HEAL, "Healing flask", Keys.H),
        SAVE(Action.SAVE, "Manual save", Keys.K),
        PAUSE(Action.PAUSE, "Pause", Keys.ESCAPE),
        DAMAGE_NUMBERS(Action.TOGGLE_DAMAGE_NUMBERS, "Damage numbers", Keys.N),
        JOURNAL(Action.JOURNAL, "Field journal", Keys.U),
        QUICK_ONE(Action.QUICK_ONE, "Quick slot 1", Keys.NUM_1),
        QUICK_TWO(Action.QUICK_TWO, "Quick slot 2", Keys.NUM_2),
        QUICK_THREE(Action.QUICK_THREE, "Quick slot 3", Keys.NUM_3),
        INVENTORY(Action.INVENTORY, "Inventory", Keys.I),
        WORLD_MAP(Action.WORLD_MAP, "World map", Keys.M);

        public final Action action;
        public final String label;
        public final int defaultKey;
        Control(Action action, String label, int defaultKey) {
            this.action = action;
            this.label = label;
            this.defaultKey = defaultKey;
        }
        String preference() { return "key-" + name().toLowerCase(Locale.ROOT); }
    }

    private final EnumMap<Control, Integer> keys = new EnumMap<>(Control.class);

    public KeyBindings() { restoreDefaults(); }
    public void restoreDefaults() {
        for (var control : Control.values()) keys.put(control, control.defaultKey);
    }

    public int key(Control control) { return keys.get(control); }
    public String label(Control control) { return keyLabel(key(control)); }

    public Action action(int code) {
        for (var entry : keys.entrySet()) if (entry.getValue() == code) return entry.getKey().action;
        return null;
    }

    public static String keyLabel(int key) {
        if (key <= 0 || key > 255) return "Unknown";
        if (key == Keys.ESCAPE) return "Esc";
        String label = Keys.toString(key);
        return label == null ? "Unknown" : label;
    }

    /** Empty string means accepted. A rejected edit changes neither binding. */
    public String bind(Control control, int key) {
        if (!allowed(control, key)) return keyLabel(key) + " is reserved or is not a supported key.";
        for (var that : Control.values()) {
            if (that != control && key(that) == key) return keyLabel(key) + " is already bound to " + that.label + ".";
        }
        keys.put(control, key);
        return "";
    }

    private static boolean allowed(Control control, int key) {
        if (key <= 0 || key > 255 || Keys.toString(key) == null) return false;
        return switch (key) {
            case Keys.ESCAPE -> control == Control.PAUSE;
            case Keys.UP, Keys.DOWN, Keys.LEFT, Keys.RIGHT, Keys.ENTER, Keys.FORWARD_DEL -> false;
            default -> true;
        };
    }

    public void load(Preferences prefs) { load(control -> prefs.getInteger(control.preference(), control.defaultKey)); }

    void load(ToIntFunction<Control> read) {
        var candidate = new EnumMap<Control, Integer>(Control.class);
        var used = new HashSet<Integer>();
        for (var control : Control.values()) {
            int value = read.applyAsInt(control);
            if ((control == Control.JOURNAL || control.ordinal() >= Control.QUICK_ONE.ordinal())
                && value == control.defaultKey && used.contains(value)) {
                value = java.util.stream.IntStream.rangeClosed(Keys.A, Keys.Z)
                    .filter(key -> !used.contains(key)).findFirst().orElse(control.defaultKey);
            }
            if (!allowed(control, value) || !used.add(value)) {
                restoreDefaults();
                return;
            }
            candidate.put(control, value);
        }
        keys.putAll(candidate);
    }

    public void save(Preferences prefs) {
        for (var control : Control.values()) prefs.putInteger(control.preference(), key(control));
        prefs.flush();
    }
}

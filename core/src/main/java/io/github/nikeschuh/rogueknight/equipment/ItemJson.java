package io.github.nikeschuh.rogueknight.equipment;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Rarity;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Slot;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class ItemJson {
    private ItemJson() {}

    static JsonValue parse(String source, String json) {
        try {
            return new JsonReader().parse(json);
        } catch (SerializationException error) {
            throw new IllegalArgumentException(source + ": invalid JSON", error);
        }
    }

    static ItemProperties properties(JsonValue object) {
        fields(object, "properties", Set.of("name", "rarity", "level", "slot", "requirements"), Set.of("damage", "bonuses"));
        var requirements = new EnumMap<Attribute, Integer>(Attribute.class);
        for (var field : object(object.get("requirements"), "requirements")) {
            var key = enumValue(Attribute.class, field.name(), "requirement attribute");
            putAttribute(requirements, key, integer(field, "requirement for " + key));
        }
        var bonuses = new EnumMap<Attribute, Integer>(Attribute.class);
        if (object.has("bonuses")) {
            for (var field : object(object.get("bonuses"), "bonuses")) {
                var key = enumValue(Attribute.class, field.name(), "bonus attribute");
                putAttribute(bonuses, key, integer(field, "bonus for " + key));
            }
        }
        var damage = object.get("damage");
        return new ItemProperties(string(object.get("name"), "name"),
            enumValue(Rarity.class, string(object.get("rarity"), "rarity"), "rarity"),
            integer(object.get("level"), "level"),
            enumValue(Slot.class, string(object.get("slot"), "slot"), "slot"),
            requirements, damage == null ? Optional.empty() : Optional.of(profile(damage)), bonuses);
    }

    private static Profile profile(JsonValue node) {
        fields(node, "damage", Set.of("channel", "base", "coefficients"), Set.of());
        var coefficients = new EnumMap<Attribute, Double>(Attribute.class);
        for (var field : object(node.get("coefficients"), "coefficients")) {
            var key = enumValue(Attribute.class, field.name(), "scaling attribute");
            putAttribute(coefficients, key, decimal(field, "scaling for " + key));
        }
        return new Profile(enumValue(Channel.class, string(node.get("channel"), "channel"), "damage channel"),
            decimal(node.get("base"), "base damage"), coefficients);
    }

    private static <T> void putAttribute(EnumMap<Attribute, T> map, Attribute key, T value) {
        if (map.putIfAbsent(key, value) != null) throw new IllegalArgumentException("duplicate attribute " + key);
    }

    static void fields(JsonValue node, String label, Set<String> required, Set<String> optional) {
        var seen = new HashSet<String>();
        for (var field : object(node, label)) {
            String name = field.name();
            if (!required.contains(name) && !optional.contains(name)) {
                throw new IllegalArgumentException(label + ": unknown field '" + name + "'");
            }
            if (!seen.add(name)) throw new IllegalArgumentException(label + ": duplicate field '" + name + "'");
        }
        for (String name : required) {
            if (!seen.contains(name)) throw new IllegalArgumentException(label + ": missing field '" + name + "'");
        }
    }

    private static JsonValue object(JsonValue node, String label) {
        if (node == null || !node.isObject()) throw new IllegalArgumentException(label + " must be an object");
        return node;
    }

    static String string(JsonValue node, String label) {
        if (node == null || !node.isString() || node.asString().isBlank()) {
            throw new IllegalArgumentException(label + " must be a non-empty string");
        }
        return node.asString();
    }

    static int integer(JsonValue node, String label) {
        if (node == null || !node.isLong() || node.asLong() < 0 || node.asLong() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(label + " must be a nonnegative integer");
        }
        return node.asInt();
    }

    private static double decimal(JsonValue node, String label) {
        if (node == null || !node.isNumber() || !Double.isFinite(node.asDouble()) || node.asDouble() < 0) {
            throw new IllegalArgumentException(label + " must be finite and nonnegative");
        }
        return node.asDouble();
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String value, String label) {
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("unknown " + label + " '" + value + "'");
        }
    }
}

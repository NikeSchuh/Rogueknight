package io.github.nikeschuh.rogueknight.combat.ability;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.SwordSwing;
import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityData.TargetMode;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityData.Targeting;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Reads ability records and validates them against known action clips without graphics. */
public final class AbilityCatalog {
    private static final String BUNDLED = "content/abilities.json";
    private static final ContentId ROWAN_SLASH = new ContentId("rogueknight:clip/rowan-slash");
    private static final String SLASH_METADATA = "sprites/actors/rowan-attack-slash.json";

    private final Map<ContentId, AbilityData> entries;

    private AbilityCatalog(Map<ContentId, AbilityData> entries) { this.entries = Map.copyOf(entries); }

    private static final class Bundled {
        private static final AbilityCatalog CATALOG = load(BUNDLED, read(BUNDLED),
            Map.of(ROWAN_SLASH, bundledSlashTiming()));
    }

    public static AbilityCatalog loadBundled() { return Bundled.CATALOG; }

    public Optional<AbilityData> find(ContentId id) { return Optional.ofNullable(entries.get(id)); }

    public AbilityData require(ContentId id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown ability '" + id + "'"));
    }

    public int size() { return entries.size(); }

    public static AbilityCatalog load(String source, String json, Map<ContentId, Timing> actionClips) {
        JsonValue root;
        try {
            root = new JsonReader().parse(json);
        } catch (SerializationException error) {
            throw new IllegalArgumentException(source + ": invalid JSON", error);
        }
        if (root == null || !root.isArray() || root.size == 0) {
            throw new IllegalArgumentException(source + ": expected a nonempty array of ability records");
        }
        var entries = new LinkedHashMap<ContentId, AbilityData>();
        for (var entry : root) {
            var idNode = entry.isObject() ? entry.get("id") : null;
            var where = source + " record #" + (entries.size() + 1)
                + (idNode != null && idNode.isString() ? " '" + idNode.asString() + "'" : "");
            try {
                var ability = parse(entry, actionClips);
                if (entries.putIfAbsent(ability.id(), ability) != null) {
                    throw new IllegalArgumentException("duplicate ability id '" + ability.id() + "'");
                }
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException(where + ": " + error.getMessage(), error);
            }
        }
        return new AbilityCatalog(entries);
    }

    private static AbilityData parse(JsonValue entry, Map<ContentId, Timing> clips) {
        fields(entry, "ability", "id", "name", "cost", "targeting", "damage", "actionClip", "timing", "cooldownTicks");
        var id = new ContentId(string(entry, "id"));
        var clip = new ContentId(string(entry, "actionClip"));
        var expected = clips.get(clip);
        if (expected == null) throw new IllegalArgumentException("unknown actionClip '" + clip + "'");

        var cost = entry.get("cost");
        fields(cost, "cost", "focus", "stamina");
        var targeting = entry.get("targeting");
        fields(targeting, "targeting", "mode", "range", "halfAngleDegrees");
        var damage = entry.get("damage");
        fields(damage, "damage", "channel", "base", "coefficients");
        var channel = enumField(Channel.class, string(damage, "channel"), "damage channel");
        var coefficients = object(damage.get("coefficients"), "coefficients");
        var values = new EnumMap<Attribute, Double>(Attribute.class);
        for (var coefficient : coefficients) {
            var attribute = enumField(Attribute.class, coefficient.name(), "damage attribute");
            double value = decimal(coefficient, "coefficient '" + coefficient.name() + "'");
            if (values.putIfAbsent(attribute, value) != null) {
                throw new IllegalArgumentException("duplicate damage attribute '" + coefficient.name() + "'");
            }
        }

        var authored = entry.get("timing");
        fields(authored, "timing", "startupTicks", "activeTicks", "recoveryTicks");
        var timing = new Timing(integer(authored, "startupTicks"), integer(authored, "activeTicks"),
            integer(authored, "recoveryTicks"));
        if (!timing.equals(expected)) throw new IllegalArgumentException("timing " + timing
            + " does not match actionClip '" + clip + "' (" + expected + ")");

        return new AbilityData(id, string(entry, "name"), new Cost(integer(cost, "focus"), integer(cost, "stamina")),
            new Targeting(enumField(TargetMode.class, string(targeting, "mode"), "targeting mode"),
                decimal(targeting.get("range"), "range"), decimal(targeting.get("halfAngleDegrees"), "halfAngleDegrees")),
            new Profile(channel, decimal(damage.get("base"), "base"), values), clip, timing,
            integer(entry, "cooldownTicks"));
    }

    private static Timing bundledSlashTiming() {
        var clip = ActorClipData.parseSlash(SLASH_METADATA, read(SLASH_METADATA), 96, 96);
        Timing expected = null;
        for (var facing : ActorFacing.values()) {
            var action = clip.clip(facing);
            var frames = action.frames();
            if (action.looping() || frames.size() != 3 || !SwordSwing.CONTACT_EVENT.equals(frames.get(1).event())) {
                throw new IllegalArgumentException(SLASH_METADATA + ": expected a three-frame one-shot with contact on frame 2");
            }
            var timing = Timing.fromMillis(frames.get(0).durationMs(), frames.get(1).durationMs(), frames.get(2).durationMs());
            if (expected != null && !expected.equals(timing)) {
                throw new IllegalArgumentException(SLASH_METADATA + ": action phase timing differs by facing");
            }
            expected = timing;
        }
        return expected;
    }

    private static JsonValue object(JsonValue value, String field) {
        if (value == null || !value.isObject()) throw new IllegalArgumentException(field + " must be an object");
        return value;
    }

    private static void fields(JsonValue value, String label, String... names) {
        var required = Set.of(names);
        var seen = new java.util.HashSet<String>();
        for (var field : object(value, label)) {
            if (!required.contains(field.name())) throw new IllegalArgumentException("unknown " + label + " field '" + field.name() + "'");
            if (!seen.add(field.name())) throw new IllegalArgumentException("duplicate " + label + " field '" + field.name() + "'");
        }
        for (String name : names) {
            if (!seen.contains(name)) throw new IllegalArgumentException(label + " is missing '" + name + "'");
        }
    }

    private static <T extends Enum<T>> T enumField(Class<T> type, String value, String label) {
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("unknown " + label + " '" + value + "'");
        }
    }

    private static String string(JsonValue parent, String field) {
        var value = parent.get(field);
        if (!value.isString() || value.asString().isBlank()) {
            throw new IllegalArgumentException(field + " must be a nonempty string");
        }
        return value.asString();
    }

    private static int integer(JsonValue parent, String field) {
        var value = parent.get(field);
        if (!value.isLong() || value.asLong() < 0 || value.asLong() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(field + " must be a nonnegative integer");
        }
        return value.asInt();
    }

    private static double decimal(JsonValue value, String field) {
        if (!value.isNumber() || !Double.isFinite(value.asDouble())) {
            throw new IllegalArgumentException(field + " must be a finite number");
        }
        return value.asDouble();
    }

    private static String read(String path) {
        try (var stream = AbilityCatalog.class.getClassLoader().getResourceAsStream(path)) {
            if (stream == null) throw new IllegalArgumentException(path + ": missing ability resource");
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalArgumentException(path + ": could not read ability resource", error);
        }
    }
}

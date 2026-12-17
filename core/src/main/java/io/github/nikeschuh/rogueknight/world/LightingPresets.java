package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapProperties;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Authored ambient multipliers for the world composite; point lights remain independent. */
public final class LightingPresets {
    public static final String ROOM_PROPERTY = "lightingPreset";
    static final String DATA = "/content/lighting-presets.json";

    public record Ambient(float red, float green, float blue) {
        public Ambient {
            if (!unit(red) || !unit(green) || !unit(blue)) {
                throw new IllegalArgumentException("Expected three finite ambient channels in [0,1]");
            }
        }

        private static boolean unit(float value) { return value >= 0 && value <= 1; }
    }

    /** The pre-preset world exposure, retained for layouts without an authored choice. */
    public static final Ambient DEFAULT = new Ambient(.52f, .52f, .60f);

    private final Map<ContentId, Ambient> named;

    private LightingPresets(Map<ContentId, Ambient> named) { this.named = Map.copyOf(named); }

    public static LightingPresets authored() { return Authored.PRESETS; }

    private static final class Authored {
        private static final LightingPresets PRESETS = load();
    }

    private static LightingPresets load() {
        try (var input = LightingPresets.class.getResourceAsStream(DATA)) {
            if (input == null) throw new IllegalStateException("Missing lighting preset data " + DATA);
            return read(DATA, new JsonReader().parse(input));
        } catch (IOException error) {
            throw new IllegalStateException("Could not close lighting preset data " + DATA, error);
        }
    }

    static LightingPresets read(String source, JsonValue data) {
        if (!data.isArray()) throw new IllegalArgumentException(source + ": Expected a lighting preset array");
        var names = new LinkedHashMap<ContentId, Ambient>();
        int index = 0;
        for (var entry : data) {
            String name = "#" + index++;
            try {
                var id = entry.get("id");
                if (!entry.isObject() || id == null || !id.isString()) {
                    throw new IllegalArgumentException("Expected a text preset ID");
                }
                name = id.asString();
                var key = new ContentId(name);
                var ambient = entry.get("ambient");
                if (ambient == null || !ambient.isArray() || ambient.size != 3) {
                    throw new IllegalArgumentException("Expected ambient [red, green, blue]");
                }
                var preset = new Ambient(channel(ambient.get(0)), channel(ambient.get(1)), channel(ambient.get(2)));
                if (names.putIfAbsent(key, preset) != null) {
                    throw new IllegalArgumentException("Duplicate preset ID");
                }
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException(source + ": invalid lighting preset " + name + ": "
                    + error.getMessage(), error);
            }
        }
        if (names.isEmpty()) throw new IllegalArgumentException(source + ": No lighting presets");
        return new LightingPresets(names);
    }

    private static float channel(JsonValue value) {
        if (!value.isNumber()) throw new IllegalArgumentException("Ambient channels must be numeric");
        return value.asFloat();
    }

    public Ambient require(ContentId id) {
        var preset = named.get(id);
        if (preset == null) throw new IllegalArgumentException("Unknown lighting preset '" + id + "'");
        return preset;
    }

    public Ambient select(String file, MapProperties props) {
        var raw = props.get(ROOM_PROPERTY);
        if (raw == null) return DEFAULT;
        try {
            if (!(raw instanceof String text)) throw new IllegalArgumentException("Expected a text lighting preset ID");
            return require(new ContentId(text));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(file + ": invalid " + ROOM_PROPERTY + ": " + error.getMessage(), error);
        }
    }
}

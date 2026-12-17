package io.github.nikeschuh.rogueknight.cinematic;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Reads the small versioned cutscene format without requiring a graphics context. */
public final class CutsceneLoader {
    private CutsceneLoader() {}

    public static CutsceneTimeline read(Reader reader, String source) {
        try {
            var object = new JsonReader().parse(reader);
            if (integer(object, "version") != 1) throw new IllegalArgumentException("Unsupported cutscene version");
            return new CutsceneTimeline(new ContentId(string(object, "id")), integer(object, "durationTicks"),
                list(object, "backdrops", j -> new CutsceneTimeline.Backdrop(span(j), string(j, "asset"), integer(j, "x"), integer(j, "y"))),
                list(object, "sprites", CutsceneLoader::sprite),
                list(object, "camera", j -> new CutsceneTimeline.CameraHold(span(j), integer(j, "centerX"), integer(j, "centerY"))),
                list(object, "captions", j -> new CutsceneTimeline.Caption(span(j), string(j, "text"))),
                list(object, "audio", j -> new CutsceneTimeline.AudioCue(integer(j, "tick"), string(j, "asset"), number(j, "gain"))), beats(object), storyCue(object));
        } catch (RuntimeException error) {
            throw new IllegalArgumentException(source + ": " + error.getMessage(), error);
        }
    }

    private static List<Integer> beats(JsonValue root) {
        var beats = root.get("advanceTicks");
        if (beats == null) return List.of();
        if (!beats.isArray()) throw new IllegalArgumentException("Expected array advanceTicks");
        var result = new ArrayList<Integer>();
        for (var beat : beats) result.add(integerValue(beat, "advanceTicks entry"));
        return result;
    }

    private static CutsceneTimeline.StoryCue storyCue(JsonValue root) {
        var cue = root.get("storyCue");
        if (cue == null) return null;
        if (!cue.isObject()) throw new IllegalArgumentException("Expected object storyCue");
        var flags = cue.require("endFlags");
        if (!flags.isArray()) throw new IllegalArgumentException("Expected array endFlags");
        var result = new ArrayList<ContentId>();
        for (var flag : flags) {
            if (!flag.isString()) throw new IllegalArgumentException("Expected flag ID");
            result.add(new ContentId(flag.asString()));
        }
        return new CutsceneTimeline.StoryCue(integer(cue, "tick"), result);
    }

    private static CutsceneTimeline.Span span(JsonValue j) {
        return new CutsceneTimeline.Span(integer(j, "startTick"), integer(j, "endTick"));
    }

    private static CutsceneTimeline.SpriteClip sprite(JsonValue j) {
        var loop = j.require("loop");
        if (!loop.isBoolean()) throw new IllegalArgumentException("Expected boolean loop");
        return new CutsceneTimeline.SpriteClip(span(j), string(j, "asset"), integer(j, "x"), integer(j, "y"),
            integer(j, "width"), integer(j, "height"), integer(j, "row"), integer(j, "pivotX"), integer(j, "pivotY"),
            loop.asBoolean(), list(j, "frames", f -> new CutsceneTimeline.Frame(integer(f, "column"), integer(f, "durationTicks"))));
    }

    private static int integer(JsonValue j, String key) {
        return integerValue(j.require(key), key);
    }

    private static int integerValue(JsonValue value, String key) {
        if (!value.isLong() || value.asLong() < Integer.MIN_VALUE || value.asLong() > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Expected integer " + key);
        return value.asInt();
    }

    private static String string(JsonValue j, String key) {
        var value = j.require(key);
        if (!value.isString()) throw new IllegalArgumentException("Expected string " + key);
        return value.asString();
    }

    private static float number(JsonValue j, String key) {
        var value = j.require(key);
        if (!value.isNumber()) throw new IllegalArgumentException("Expected number " + key);
        return value.asFloat();
    }

    private static <T> List<T> list(JsonValue j, String key, Function<JsonValue, T> mapper) {
        var value = j.require(key);
        if (!value.isArray()) throw new IllegalArgumentException("Expected array " + key);
        var parsed = new ArrayList<T>();
        for (var entry : value) {
            if (!entry.isObject()) throw new IllegalArgumentException("Expected an object in " + key);
            parsed.add(mapper.apply(entry));
        }
        return parsed;
    }
}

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
                list(object, "audio", j -> new CutsceneTimeline.AudioCue(integer(j, "tick"), string(j, "asset"), number(j, "gain"))));
        } catch (RuntimeException error) {
            throw new IllegalArgumentException(source + ": " + error.getMessage(), error);
        }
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
        var value = j.require(key);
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

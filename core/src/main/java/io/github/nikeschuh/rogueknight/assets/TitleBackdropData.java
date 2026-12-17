package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.List;

/** Top-left authored coordinates; playback uses only a cropped transparent flame overlay. */
public record TitleBackdropData(String image, int width, int height, Flame flame) {
    public record Frame(String file, int durationMs) {
        public Frame {
            checkPng(file);
            if (durationMs <= 0 || durationMs > 5000) throw new IllegalArgumentException("Invalid flame duration");
        }
    }

    public record Flame(int x, int y, int width, int height, List<Frame> frames) {
        public Flame {
            frames = List.copyOf(frames);
            if (x < 0 || y < 0 || width < 1 || height < 1 || frames.size() < 2 || frames.size() > 64) {
                throw new IllegalArgumentException("Invalid flame bounds or frame count");
            }
        }

        public int durationMs() { return frames.stream().mapToInt(Frame::durationMs).sum(); }

        public int frameAt(long elapsedMs) {
            long remaining = Math.floorMod(elapsedMs, durationMs());
            for (int i = 0; i < frames.size(); i++) {
                remaining -= frames.get(i).durationMs();
                if (remaining < 0) return i;
            }
            throw new IllegalStateException("Frame timings out of sync");
        }
    }

    public record Layout(float x, float y, float scale) {}

    public TitleBackdropData {
        checkPng(image);
        if (width <= 0 || height <= 0 || (long) width * 9 != (long) height * 16
            || (long) flame.x() + flame.width() > width || (long) flame.y() + flame.height() > height) {
            throw new IllegalArgumentException("Expected 16:9 art with the flame wholly inside it");
        }
    }

    public Layout fit(int viewportWidth, int viewportHeight) {
        float scale = Math.min(viewportWidth / (float) width, viewportHeight / (float) height);
        return new Layout(Math.round((viewportWidth - width * scale) / 2f),
            Math.round((viewportHeight - height * scale) / 2f), scale);
    }

    public static TitleBackdropData parse(String source, String json) {
        try {
            var root = new JsonReader().parse(json);
            var flame = root.require("flame");
            var list = flame.require("frames");
            if (!list.isArray()) throw new IllegalArgumentException("Expected frames array");
            var frames = new ArrayList<Frame>();
            for (var entry : list) frames.add(new Frame(entry.getString("file"), intValue(entry, "durationMs")));
            return new TitleBackdropData(root.getString("image"), intValue(root, "width"), intValue(root, "height"),
                new Flame(intValue(flame, "x"), intValue(flame, "y"), intValue(flame, "width"), intValue(flame, "height"), frames));
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException(source + ": " + failure.getMessage(), failure);
        }
    }

    private static int intValue(JsonValue object, String key) {
        var value = object.require(key);
        if (!value.isLong() || value.asLong() < Integer.MIN_VALUE || value.asLong() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(key + " must be a whole number");
        }
        return value.asInt();
    }

    private static void checkPng(String file) {
        if (file == null || !file.matches("[a-z][a-z0-9-]*\\.png")) throw new IllegalArgumentException("Invalid backdrop PNG: " + file);
    }
}

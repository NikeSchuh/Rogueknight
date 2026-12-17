package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.utils.JsonReader;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.ArrayList;
import java.util.List;

/** Timing and pivot for a horizontal strip of untrimmed world-pixel frames. */
public record PixelEffectData(ContentId id, int cellSize, int pivotX, int pivotY,
                              List<Frame> frames, int durationMs) {
    public record Frame(int column, int durationMs) {}

    public static PixelEffectData parse(String source, String json, int width, int height) {
        try {
            var root = new JsonReader().parse(json);
            if (root.getInt("version") != 1 || !root.getBoolean("loop")) {
                throw new IllegalArgumentException("expected version 1 looping data");
            }
            var id = new ContentId(root.getString("id"));
            int size = root.getInt("cellSize");
            var pivot = root.get("pivot");
            var list = root.get("frames");
            if (size != 16 || height != size || list == null || !list.isArray() || list.size == 0
                || width != (long) size * list.size || pivot == null || !pivot.isArray() || pivot.size != 2) {
                throw new IllegalArgumentException("bad strip dimensions or pivot");
            }
            int x = pivot.getInt(0), y = pivot.getInt(1);
            if (x < 0 || x > size || y < 0 || y > size) throw new IllegalArgumentException("pivot outside cell");
            var frames = new ArrayList<Frame>(list.size);
            int total = 0;
            for (var entry : list) {
                int column = entry.getInt("column"), time = entry.getInt("durationMs");
                if (column != frames.size() || time < 1 || time > 10_000) {
                    throw new IllegalArgumentException("bad frame column or duration");
                }
                frames.add(new Frame(column, time));
                total = Math.addExact(total, time);
            }
            return new PixelEffectData(id, size, x, y, List.copyOf(frames), total);
        } catch (RuntimeException error) {
            throw new IllegalArgumentException(source + ": " + error.getMessage(), error);
        }
    }

    public int columnAt(long timeMs, boolean looping) {
        if (timeMs < 0 || !looping && timeMs >= durationMs) return -1;
        long local = timeMs % durationMs;
        for (var frame : frames) {
            if (local < frame.durationMs()) return frame.column();
            local -= frame.durationMs();
        }
        throw new AssertionError("Invalid accumulated effect timings");
    }
}

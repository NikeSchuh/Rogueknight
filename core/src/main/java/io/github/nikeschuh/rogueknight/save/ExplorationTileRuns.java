package io.github.nikeschuh.rogueknight.save;

import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Tile;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** Canonical y-up room-local exploration: singleton [x,y], or horizontal run [x,y,length]. */
final class ExplorationTileRuns {
    // Limit expansion of compact, untrusted save input without restricting ordinary room dimensions.
    static final int MAX_TILES_PER_ROOM = 262_144;
    static final int MAX_TILES_PER_SAVE = 1_048_576;

    private ExplorationTileRuns() {}

    static void write(JsonWriter json, Set<Tile> tiles, String path) throws IOException {
        if (tiles.size() > MAX_TILES_PER_ROOM) throw SaveCodec.bad(path, "too many explored tiles");
        var sorted = tiles.stream().sorted(Comparator.comparingInt(Tile::y).thenComparingInt(Tile::x)).iterator();
        if (!sorted.hasNext()) return;
        Tile start = sorted.next();
        int length = 1;
        while (sorted.hasNext()) {
            var tile = sorted.next();
            if (tile.y() == start.y() && tile.x() == (long) start.x() + length) {
                length++;
            } else {
                writeRun(json, start, length);
                start = tile;
                length = 1;
            }
        }
        writeRun(json, start, length);
    }

    private static void writeRun(JsonWriter json, Tile start, int length) throws IOException {
        json.array().value(start.x()).value(start.y());
        if (length > 1) json.value(length);
        json.pop();
    }

    static Set<Tile> read(JsonValue value, String path, int remainingSaveBudget) {
        if (!value.isArray()) throw SaveCodec.bad(path, "expected an array of tile pairs or runs");
        int budget = Math.min(MAX_TILES_PER_ROOM, remainingSaveBudget);
        var result = new HashSet<Tile>();
        for (var run : value) {
            if (!run.isArray() || (run.size != 2 && run.size != 3)) {
                throw SaveCodec.bad(path, "expected [x,y] or [x,y,length]");
            }
            int x = integer(run.get(0), path + ".x");
            int y = integer(run.get(1), path + ".y");
            int length = run.size == 2 ? 1 : integer(run.get(2), path + ".length");
            if (length < 1 || (long) x + length - 1 > Integer.MAX_VALUE) {
                throw SaveCodec.bad(path, "invalid explored tile run length");
            }
            if (length > budget - result.size()) throw SaveCodec.bad(path, "too many explored tiles");
            for (int i = 0; i < length; i++) {
                var tile = new Tile(x + i, y);
                if (!result.add(tile)) throw SaveCodec.bad(path, "duplicate tile " + tile);
            }
        }
        return result;
    }

    private static int integer(JsonValue node, String path) {
        if (!node.isLong() || node.asLong() < 0 || node.asLong() > Integer.MAX_VALUE) {
            throw SaveCodec.bad(path, "expected a nonnegative integer");
        }
        return node.asInt();
    }
}

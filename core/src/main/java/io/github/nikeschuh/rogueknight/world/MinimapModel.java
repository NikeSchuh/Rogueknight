package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Predicate;

/** Read-only map geometry plus explicit, durable observations of usable exit prompts. */
public final class MinimapModel {
    public enum Kind { SHRINE, EXIT }
    public record Marker(String id, Kind kind, float x, float y) {}
    public record Terrain(List<RoomMap.Box> floor, List<RoomMap.Box> walls) {
        public Terrain { floor = List.copyOf(floor); walls = List.copyOf(walls); }
    }

    private record Authored(Marker marker, ContentId receipt) {}

    private final ContentId roomId;
    private final RunProgress run;
    private final RoomMap room;
    private final int columns;
    private final int rows;
    private final float tileWidth;
    private final float tileHeight;
    private final List<Authored> markers;

    public MinimapModel(ContentId roomId, RoomMap room, RunProgress run) {
        this.roomId = roomId;
        this.room = room;
        this.run = run;
        var grid = (TiledMapTileLayer) room.map().getLayers().get("ground");
        columns = grid.getWidth();
        rows = grid.getHeight();
        tileWidth = grid.getTileWidth();
        tileHeight = grid.getTileHeight();
        var authored = new ArrayList<Authored>();
        for (var target : room.interactables()) {
            if (room.minimapExit(target.id())) {
                authored.add(new Authored(marker(target, Kind.EXIT), exitReceipt(roomId, target.id())));
            } else if (room.shrines().contains(target)) {
                authored.add(new Authored(marker(target, Kind.SHRINE), new ContentId("rogueknight:shrine/" + target.id())));
            }
        }
        markers = List.copyOf(authored);
    }

    public float width() { return columns * tileWidth; }
    public float height() { return rows * tileHeight; }

    /** Caller passes only the selected, in-range usable door prompt, never every door in the room. */
    public boolean observeExit(String id) {
        for (var marker : markers) {
            if (marker.marker.kind != Kind.EXIT || !marker.marker.id.equals(id)) continue;
            return run.discoverLandmark(marker.receipt);
        }
        return false;
    }

    public List<Marker> markers(Predicate<String> exitAllowed) {
        return markers.stream().filter(m -> m.marker.kind == Kind.EXIT
            ? run.flag(m.receipt) && exitAllowed.test(m.marker.id)
            : exploredNear(m.marker) || (roomId.equals(run.shrine().roomId()) && m.receipt.equals(run.shrine().shrineId())))
            .map(Authored::marker).toList();
    }

    /** Return only viewport terrain. Walls may be seen along the edge of a known cell, never across unexplored space. */
    public Terrain terrain(float minX, float minY, float maxX, float maxY) {
        if (!(maxX > minX && maxY > minY) || !Float.isFinite(minX) || !Float.isFinite(maxX)
            || !Float.isFinite(minY) || !Float.isFinite(maxY)) return new Terrain(List.of(), List.of());
        int fromX = Math.max(0, tileX(minX));
        int fromY = Math.max(0, tileY(minY));
        int toX = Math.min(columns, (int) Math.ceil(maxX / tileWidth));
        int toY = Math.min(rows, (int) Math.ceil(maxY / tileHeight));
        var floor = new ArrayList<RoomMap.Box>();
        var walls = new ArrayList<RoomMap.Box>();
        for (int y = fromY; y < toY; y++) for (int x = fromX; x < toX; x++) {
            boolean known = visited(x, y);
            if (!known && !nearVisited(x, y)) continue;
            float left = x * tileWidth, bottom = y * tileHeight;
            if (known) floor.add(new RoomMap.Box(left, bottom, tileWidth, tileHeight));
            for (var wall : room.collision()) {
                float a = Math.max(left, wall.x()), b = Math.max(bottom, wall.y());
                float c = Math.min(left + tileWidth, wall.x() + wall.width());
                float d = Math.min(bottom + tileHeight, wall.y() + wall.height());
                if (a < c && b < d) walls.add(new RoomMap.Box(a, b, c - a, d - b));
            }
        }
        return new Terrain(floor, walls);
    }

    private boolean exploredNear(Marker marker) {
        int x = tileX(marker.x), y = tileY(marker.y);
        return visited(x, y) || nearVisited(x, y);
    }

    private boolean nearVisited(int x, int y) {
        return visited(x - 1, y) || visited(x + 1, y) || visited(x, y - 1) || visited(x, y + 1);
    }

    private boolean visited(int x, int y) {
        return x >= 0 && y >= 0 && x < columns && y < rows && run.visitedTile(roomId, x, y);
    }

    private int tileX(float x) { return (int) Math.floor(x / tileWidth); }
    private int tileY(float y) { return (int) Math.floor(y / tileHeight); }

    private static Marker marker(InteractionTargeting.Target target, Kind kind) {
        return new Marker(target.id(), kind, (float) target.centerX(), (float) target.centerY());
    }

    static ContentId exitReceipt(ContentId roomId, String localId) {
        // Tiled object names are not constrained to ContentId syntax; preserve exact identity without slug collisions.
        String encoded = HexFormat.of().formatHex(localId.getBytes(StandardCharsets.UTF_8));
        return new ContentId("rogueknight:landmark/" + roomId.value().replace(':', '/') + "/exit/" + encoded);
    }
}

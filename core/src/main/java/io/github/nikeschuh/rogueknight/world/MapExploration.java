package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/** Observes the player's feet; durable state belongs to the current run, not the room asset. */
public final class MapExploration {
    private static final Pattern LOCAL_ID = Pattern.compile("[a-z0-9_-]+");
    private static final String FLAG_ROOT = "rogueknight:landmark/";

    public record Landmark(String id, String label, RoomMap.Box bounds) {}
    private record Marker(Landmark landmark, ContentId flag) {}

    private final ContentId mapId;
    private final RunProgress run;
    private final int width;
    private final int height;
    private final int tileWidth;
    private final int tileHeight;
    private final List<Marker> markers;
    private int lastTileX = -1;
    private int lastTileY = -1;

    public MapExploration(ContentId mapId, RoomMap room, RunProgress run) {
        this.mapId = Objects.requireNonNull(mapId);
        this.run = Objects.requireNonNull(run);
        var ground = (TiledMapTileLayer) room.map().getLayers().get("ground");
        width = ground.getWidth();
        height = ground.getHeight();
        tileWidth = ground.getTileWidth();
        tileHeight = ground.getTileHeight();
        if (width <= 0 || height <= 0 || tileWidth <= 0 || tileHeight <= 0) {
            throw new IllegalArgumentException(room.source() + ": invalid dimensions for exploration");
        }
        markers = readMarkers(room);
    }

    /** Marks a tile and returns landmarks first discovered during this observation. */
    public List<Landmark> observe(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || y < 0
            || x >= (double) width * tileWidth || y >= (double) height * tileHeight) return List.of();

        int tileX = (int) (x / tileWidth);
        int tileY = (int) (y / tileHeight);
        if (tileX != lastTileX || tileY != lastTileY) {
            run.visit(mapId, tileX, tileY);
            lastTileX = tileX;
            lastTileY = tileY;
        }
        List<Landmark> discoveries = null;
        for (var marker : markers) {
            var bounds = marker.landmark().bounds();
            if (inside(bounds, x, y) && run.discoverLandmark(marker.flag())) {
                if (discoveries == null) discoveries = new ArrayList<>();
                discoveries.add(marker.landmark());
            }
        }
        return discoveries == null ? List.of() : List.copyOf(discoveries);
    }

    public boolean visited(int x, int y) { return run.visitedTile(mapId, x, y); }

    /** Returned in authored map order. A rebuilt room queries the same persistent receipts. */
    public List<Landmark> discoveredLandmarks() {
        return markers.stream().filter(marker -> run.flag(marker.flag())).map(Marker::landmark).toList();
    }

    public static ContentId landmarkFlag(ContentId mapId, String localId) {
        if (localId == null || !LOCAL_ID.matcher(localId).matches()) {
            throw new IllegalArgumentException("Expected a single lowercase landmark ID segment");
        }
        return new ContentId(FLAG_ROOT + mapId.value().replace(':', '/') + "/" + localId);
    }

    private List<Marker> readMarkers(RoomMap room) {
        var layer = room.map().getLayers().get("landmarks");
        if (layer == null) return List.of();
        if (layer instanceof TiledMapTileLayer) {
            throw new IllegalArgumentException(room.source() + ": landmarks must be an object layer");
        }
        var result = new ArrayList<Marker>();
        var ids = new HashSet<ContentId>();
        for (var object : layer.getObjects()) {
            try {
                var id = object.getName();
                var flag = landmarkFlag(mapId, id);
                if (!ids.add(flag)) throw new IllegalArgumentException("duplicate ID");
                var rotation = object.getProperties().get("rotation");
                if (!(object instanceof RectangleMapObject rect)
                    || (rotation != null && (!(rotation instanceof Number n) || n.doubleValue() != 0))) {
                    throw new IllegalArgumentException("expected an axis-aligned rectangle");
                }
                var b = rect.getRectangle();
                if (!Float.isFinite(b.x) || !Float.isFinite(b.y) || !Float.isFinite(b.width)
                    || !Float.isFinite(b.height) || b.x < 0 || b.y < 0 || b.width <= 0 || b.height <= 0
                    || (double) b.x + b.width > room.width() || (double) b.y + b.height > room.height()) {
                    throw new IllegalArgumentException("rectangle must be nonempty and inside the room");
                }
                if (!(object.getProperties().get("label") instanceof String label) || label.isBlank()) {
                    throw new IllegalArgumentException("expected a nonempty label");
                }
                result.add(new Marker(new Landmark(id, label.strip(), new RoomMap.Box(b.x, b.y, b.width, b.height)), flag));
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException(room.source() + ": landmark '" + object.getName() + "': "
                    + error.getMessage(), error);
            }
        }
        return List.copyOf(result);
    }

    private static boolean inside(RoomMap.Box b, double x, double y) {
        return x >= b.x() && x < (double) b.x() + b.width()
            && y >= b.y() && y < (double) b.y() + b.height();
    }
}

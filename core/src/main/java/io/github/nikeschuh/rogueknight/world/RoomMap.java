package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import io.github.nikeschuh.rogueknight.content.ContentId;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Validates and exposes a loaded Tiled room in libGDX's y-up pixel coordinates. */
public final class RoomMap {
    public static final int PLAYER_SIZE = 16;

    public record Box(float x, float y, float width, float height) {}
    public record Spawn(float x, float y) {}

    private final TiledMap map;
    private final Map<String, DoorLink> doors = new LinkedHashMap<>();
    public record DoorLink(ContentId destinationRoom, String destinationSpawn, String arrivalDoor) {}
    private final int ground;
    private final int walls;
    private final int overheads;
    private final List<Box> collision;
    private final Map<String, Spawn> spawns;
    private final List<InteractionTargeting.Target> interactables;

    public RoomMap(String file, TiledMap map) {
        this.map = map;
        ground = tileLayer(file, "ground");
        walls = tileLayer(file, "walls");
        overheads = tileLayer(file, "overheads");
        var boxes = new ArrayList<Box>();
        for (var object : objectLayer(file, "collision").getObjects()) {
            if (!(object instanceof RectangleMapObject rectangle)) {
                throw new IllegalArgumentException(file + ": collision objects must be rectangles");
            }
            var b = rectangle.getRectangle();
            if (!(b.width > 0 && b.height > 0)) throw new IllegalArgumentException(file + ": empty collision rectangle");
            boxes.add(new Box(b.x, b.y, b.width, b.height));
        }
        collision = List.copyOf(boxes);
        var names = new LinkedHashMap<String, Spawn>();
        for (var object : objectLayer(file, "spawns").getObjects()) {
            var name = object.getName();
            if (name == null || name.isBlank() || !(object instanceof RectangleMapObject rectangle)) {
                throw new IllegalArgumentException(file + ": spawns must be named rectangles");
            }
            var b = rectangle.getRectangle();
            if (names.putIfAbsent(name, new Spawn(b.x + b.width / 2, b.y + b.height / 2)) != null) {
                throw new IllegalArgumentException(file + ": duplicate spawn '" + name + "'");
            }
        }
        if (!names.containsKey("player")) {
            throw new IllegalArgumentException(file + ": missing player spawn named 'player' in layer 'spawns'");
        }
        spawns = Map.copyOf(names);
        interactables = loadInteractables(file);
    }

    private List<InteractionTargeting.Target> loadInteractables(String file) {
        var layer = map.getLayers().get("interactables");
        if (layer == null) return List.of();
        var targets = new LinkedHashMap<String, InteractionTargeting.Target>();
        for (var object : layer.getObjects()) {
            var id = object.getName();
            var prompt = object.getProperties().get("prompt", String.class);
            if (id == null || id.isBlank() || prompt == null || prompt.isBlank()
                || !(object instanceof RectangleMapObject rectangle)) {
                throw new IllegalArgumentException(file + ": interactables need a named rectangle and a prompt");
            }
            var b = rectangle.getRectangle();
            if (!(b.width > 0 && b.height > 0)) throw new IllegalArgumentException(file + ": empty interactable '" + id + "'");
            var previous = targets.putIfAbsent(id,
                new InteractionTargeting.Target(id, prompt, new Box(b.x, b.y, b.width, b.height)));
            if (previous != null) throw new IllegalArgumentException(file + ": duplicate interactable '" + id + "'");
            var destination = object.getProperties().get("destinationRoom", String.class);
            var arrival = object.getProperties().get("destinationSpawn", String.class);
            var reverse = object.getProperties().get("arrivalDoor", String.class);
            if (destination != null || arrival != null || reverse != null) {
                if (destination == null || destination.isBlank() || arrival == null || arrival.isBlank()
                    || reverse == null || reverse.isBlank()) {
                    throw new IllegalArgumentException(file + ": incomplete door link for '" + id + "'");
                }
                doors.put(id, new DoorLink(new ContentId(destination), arrival, reverse));
            }
        }
        return List.copyOf(targets.values());
    }

    public List<InteractionTargeting.Target> interactables() { return interactables; }

    private int tileLayer(String file, String name) {
        int index = map.getLayers().getIndex(name);
        if (index < 0 || !(map.getLayers().get(index) instanceof TiledMapTileLayer)) {
            throw new IllegalArgumentException(file + ": missing tile layer '" + name + "'");
        }
        return index;
    }

    private MapLayer objectLayer(String file, String name) {
        var layer = map.getLayers().get(name);
        if (layer == null || layer instanceof TiledMapTileLayer) {
            throw new IllegalArgumentException(file + ": missing object layer '" + name + "'");
        }
        return layer;
    }

    public TiledMap map() { return map; }
    public String title() { return map.getProperties().get("title", "Rogueknight", String.class); }
    public Map<String, DoorLink> doors() { return Map.copyOf(doors); }
    public float width() { var layer = (TiledMapTileLayer) map.getLayers().get(ground); return layer.getWidth() * layer.getTileWidth(); }
    public float height() { var layer = (TiledMapTileLayer) map.getLayers().get(ground); return layer.getHeight() * layer.getTileHeight(); }
    public int[] underActors() { return new int[]{ground, walls}; }
    public int[] overActors() { return new int[]{overheads}; }
    public List<Box> collision() { return collision; }
    public Map<String, Spawn> spawns() { return spawns; }
    public Spawn player() { return spawns.get("player"); }

    /** Tests the whole swept footprint along a straight axis-aligned path. */
    public boolean hasClearPassage(Spawn from, Spawn to, float size) {
        if (!(size > 0) || (from.x() != to.x() && from.y() != to.y())) {
            throw new IllegalArgumentException("Expected a positive footprint and an axis-aligned passage");
        }
        float half = size / 2;
        float left = Math.min(from.x(), to.x()) - half;
        float right = Math.max(from.x(), to.x()) + half;
        float bottom = Math.min(from.y(), to.y()) - half;
        float top = Math.max(from.y(), to.y()) + half;
        for (var solid : collision) {
            if (left < solid.x() + solid.width() && right > solid.x()
                && bottom < solid.y() + solid.height() && top > solid.y()) return false;
        }
        return true;
    }
}

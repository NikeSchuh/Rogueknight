package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;
import com.badlogic.gdx.maps.MapProperties;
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
    private final String source;
    private final FogProfile fog;
    private final LightingPresets.Ambient ambient;
    private final List<RoomLights.Source> lights;
    private final List<PointLight> pointLights;
    private final List<LightOcclusion.Prepared> occludedLights;
    private final boolean hasSpellWisps;
    private final List<EncounterSpawns.Marker> encounterMarkers;
    private final int enemyCap;
    private final int safeArrivalRadius;
    private final List<InteractionTargeting.Target> shrines = new ArrayList<>();
    private final Map<String, ContentId> dialogueNodes = new LinkedHashMap<>();
    private final List<InteractionTargeting.Target> dialogueMarkers = new java.util.ArrayList<>();
    private final Map<String, ContentId> factSources = new LinkedHashMap<>();
    private final List<InteractionTargeting.Target> evidenceMarkers = new ArrayList<>();
    private final Map<ContentId, Spawn> shrineSpawns = new LinkedHashMap<>();
    private final Map<String, DoorLink> doors = new LinkedHashMap<>();
    private final java.util.Set<String> scriptedExits = new java.util.HashSet<>();
    private final Map<String, ContentId> witnessRecoveries = new LinkedHashMap<>();
    private final Map<String, ContentId> propOutcomes = new LinkedHashMap<>();
    private final Map<String, String> barredPrompts = new LinkedHashMap<>();
    public record DoorLink(ContentId destinationRoom, String destinationSpawn, String arrivalDoor) {}
    private final int ground;
    private final int walls;
    private final int overheads;
    private final List<Box> collision;
    private final Map<String, Spawn> spawns;
    private final List<InteractionTargeting.Target> interactables;

    public RoomMap(String file, TiledMap map) {
        this(file, map, null);
    }

    /** Regional palette is the fallback; an authored room retains its chosen ambience. */
    public RoomMap(String file, TiledMap map, ContentId regionPalette) {
        this.map = map;
        source = file;
        fog = FogProfile.read(file, map.getProperties());
        ambient = regionPalette != null && !map.getProperties().containsKey(LightingPresets.ROOM_PROPERTY)
            ? LightingPresets.authored().require(regionPalette)
            : LightingPresets.authored().select(file, map.getProperties());
        lights = RoomLights.read(file, map);
        pointLights = lights.stream().map(RoomLights.Source::light).toList();
        hasSpellWisps = lights.stream().anyMatch(RoomLights.Source::spellWisp);
        enemyCap = nonnegativeInt(file, "enemyCap", 4);
        safeArrivalRadius = nonnegativeInt(file, "safeArrivalRadius", 64);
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
        occludedLights = LightOcclusion.prepare(pointLights, collision);
        var names = new LinkedHashMap<String, Spawn>();
        var markers = new ArrayList<EncounterSpawns.Marker>();
        for (var object : objectLayer(file, "spawns").getObjects()) {
            var name = object.getName();
            if (name == null || name.isBlank() || !(object instanceof RectangleMapObject rectangle)) {
                throw new IllegalArgumentException(file + ": spawns must be named rectangles");
            }
            var b = rectangle.getRectangle();
            var spawn = new Spawn(b.x + b.width / 2, b.y + b.height / 2);
            if (names.putIfAbsent(name, spawn) != null) {
                throw new IllegalArgumentException(file + ": duplicate spawn '" + name + "'");
            }
            var encounter = object.getProperties().get("encounter");
            if (encounter != null) {
                try {
                    if (!(encounter instanceof String id)) throw new IllegalArgumentException("Expected a text ID");
                    markers.add(new EncounterSpawns.Marker(name, new ContentId(id), spawn, outcome(object.getProperties())));
                } catch (IllegalArgumentException error) {
                    throw new IllegalArgumentException(file + ": invalid encounter on spawn '" + name + "': "
                        + error.getMessage(), error);
                }
            }
        }
        if (!names.containsKey("player")) {
            throw new IllegalArgumentException(file + ": missing player spawn named 'player' in layer 'spawns'");
        }
        spawns = Map.copyOf(names);
        encounterMarkers = List.copyOf(markers);
        interactables = loadInteractables(file);
        // An opening checkpoint can reference a safe bed without drawing a shrine prop.
        String checkpoint = map.getProperties().get("openingCheckpoint", String.class);
        if (checkpoint != null) {
            var bed = spawns.get(checkpoint);
            if (bed == null || !FootCollision.forRoom(this).canStand(bed.x(), bed.y())
                || shrineSpawns.putIfAbsent(io.github.nikeschuh.rogueknight.save.SaveSlots.OPENING_SHRINE, bed) != null) {
                throw new IllegalArgumentException(file + ": openingCheckpoint must name a unique clear spawn");
            }
        }
    }

    private static ContentId outcome(MapProperties properties) {
        var raw = properties.get("requiresOutcome");
        if (raw == null) return null;
        if (!(raw instanceof String text)) throw new IllegalArgumentException("requiresOutcome must be a text ID");
        var id = new ContentId(text);
        if (ChoiceOutcomes.parent(id).isEmpty()) throw new IllegalArgumentException("requiresOutcome must name a choice outcome");
        return id;
    }

    private int nonnegativeInt(String file, String key, int fallback) {
        var value = map.getProperties().get(key);
        if (value == null) return fallback;
        if (!(value instanceof Integer n) || n < 0) {
            throw new IllegalArgumentException(file + ": " + key + " must be a nonnegative Tiled integer");
        }
        return n;
    }

    public String source() { return source; }
    public FogProfile fog() { return fog; }
    public LightingPresets.Ambient ambientLight() { return ambient; }
    public List<RoomLights.Source> lights() { return lights; }
    public List<PointLight> pointLights() { return pointLights; }
    public List<LightOcclusion.Prepared> occludedLights() { return occludedLights; }
    public boolean hasSpellWisps() { return hasSpellWisps; }
    public List<EncounterSpawns.Marker> encounterMarkers() { return encounterMarkers; }
    public int enemyCap() { return enemyCap; }
    public int safeArrivalRadius() { return safeArrivalRadius; }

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
            try {
                var required = outcome(object.getProperties());
                if (required != null) propOutcomes.put(id, required);
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException(file + ": interactable '" + id + "': " + error.getMessage(), error);
            }
            var barred = object.getProperties().get("barredPrompt", String.class);
            if (barred != null && !barred.isBlank()) barredPrompts.put(id, barred);
            var source = object.getProperties().get("factSource", String.class);
            if (source != null) {
                try { factSources.put(id, new ContentId(source)); }
                catch (IllegalArgumentException error) {
                    throw new IllegalArgumentException(file + ": interactable '" + id + "': " + error.getMessage(), error);
                }
            }
            if (Boolean.TRUE.equals(object.getProperties().get("evidenceMarker", Boolean.class))) {
                if (source == null) throw new IllegalArgumentException(file + ": evidence marker '" + id + "' has no factSource");
                evidenceMarkers.add(targets.get(id));
            }
            var recovery = object.getProperties().get("witnessRecovery", String.class);
            if (recovery != null) {
                try { witnessRecoveries.put(id, new ContentId(recovery)); }
                catch (IllegalArgumentException error) {
                    throw new IllegalArgumentException(file + ": recovery on '" + id + "': " + error.getMessage(), error);
                }
            }
            var dialogue = object.getProperties().get("dialogueNode", String.class);
            if (dialogue != null) {
                try { dialogueNodes.put(id, new ContentId(dialogue)); }
                catch (IllegalArgumentException error) {
                    throw new IllegalArgumentException(file + ": dialogue on '" + id + "': " + error.getMessage(), error);
                }
                dialogueMarkers.add(targets.get(id));
            }
            if (Boolean.TRUE.equals(object.getProperties().get("minimapExit", Boolean.class))) {
                if (dialogue == null) throw new IllegalArgumentException(file + ": scripted exit '" + id + "' needs dialogue");
                scriptedExits.add(id);
            }
            var destination = object.getProperties().get("destinationRoom", String.class);
            var arrival = object.getProperties().get("destinationSpawn", String.class);
            var reverse = object.getProperties().get("arrivalDoor", String.class);
            var refill = object.getProperties().get("shrine", Boolean.class);
            if (Boolean.TRUE.equals(refill)) {
                if (destination != null || arrival != null || reverse != null) {
                    throw new IllegalArgumentException(file + ": shrine '" + id + "' cannot also be a door");
                }
                var spawnName = object.getProperties().get("respawnSpawn", String.class);
                var spawn = spawnName == null ? player() : spawns.get(spawnName);
                if (spawn == null || !FootCollision.forRoom(this).canStand(spawn.x(), spawn.y())) {
                    throw new IllegalArgumentException(file + ": shrine '" + id + "' has a missing or blocked respawn");
                }
                shrineSpawns.put(new ContentId("rogueknight:shrine/" + id), spawn);
                shrines.add(targets.get(id));
            }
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

    public Map<String, ContentId> witnessRecoveries() { return Map.copyOf(witnessRecoveries); }

    public ContentId witnessRecovery(String prop) { return witnessRecoveries.get(prop); }

    public ContentId propOutcome(String prop) { return propOutcomes.get(prop); }

    public String barredPrompt(String door) { return barredPrompts.getOrDefault(door, "Door barred"); }

    public Map<String, ContentId> dialogueNodes() { return Map.copyOf(dialogueNodes); }
    public ContentId dialogueNode(String target) { return dialogueNodes.get(target); }
    public List<InteractionTargeting.Target> dialogueMarkers() { return List.copyOf(dialogueMarkers); }

    public Map<String, ContentId> factSources() { return Map.copyOf(factSources); }
    public ContentId factSource(String target) { return factSources.get(target); }
    public List<InteractionTargeting.Target> evidenceMarkers() { return List.copyOf(evidenceMarkers); }

    public Spawn shrineSpawn(ContentId shrineId) { return shrineSpawns.get(shrineId); }

    public List<InteractionTargeting.Target> shrines() { return List.copyOf(shrines); }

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
    public boolean minimapExit(String id) { return doors.containsKey(id) || scriptedExits.contains(id); }
    public float width() { var layer = (TiledMapTileLayer) map.getLayers().get(ground); return layer.getWidth() * layer.getTileWidth(); }
    public float height() { var layer = (TiledMapTileLayer) map.getLayers().get(ground); return layer.getHeight() * layer.getTileHeight(); }
    public FootstepSurface surfaceAt(double x, double y) {
        return FootstepSurface.at((TiledMapTileLayer) map.getLayers().get(ground), x, y);
    }

    public int[] underActors() {
        int details = map.getLayers().getIndex("floor-details");
        return details < 0 ? new int[]{ground, walls} : new int[]{ground, walls, details};
    }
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

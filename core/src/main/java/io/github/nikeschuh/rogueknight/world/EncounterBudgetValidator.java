package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapProperties;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Checks the authored worst case before an encounter can be activated. */
public final class EncounterBudgetValidator {
    private static final String HAZARD_LAYER = "blocking-hazards";
    private static final String REFUGE = "hazard-refuge";
    private static final int MAX_OUTCOME_COMBINATIONS = 4096;
    private static final int MAX_ROUTE_POINTS = 131_072;

    private record SpawnCost(ContentId encounter, ContentId outcome, int cost) {}
    private record Load(int attackers, long cost) {}
    private record Hazard(String name, RoomMap.Box bounds) {}

    private EncounterBudgetValidator() {}

    public static void validate(ContentId roomId, RoomMap room, ContentCatalog content, ThreatTiers.Tier tier) {
        var where = room.source() + ": room '" + roomId + "'";
        try {
            EncounterSpawns.validate(room, content);
            validateRoster(where, room, content, tier);
            validateHazards(where, room);
        } catch (IllegalArgumentException error) {
            if (error.getMessage().startsWith(where + ":")) throw error;
            throw new IllegalArgumentException(where + ": " + error.getMessage(), error);
        }
    }

    private static void validateRoster(String where, RoomMap room, ContentCatalog content, ThreatTiers.Tier tier) {
        int attackerLimit = integer(where, room.map().getProperties(), "maxSimultaneousAttackers", room.enemyCap(),
            0, room.enemyCap());
        int effectiveLimit = Math.min(attackerLimit, tier.encounterLimit(room.enemyCap()));
        var markers = new LinkedHashMap<String, EncounterSpawns.Marker>();
        room.encounterMarkers().forEach(marker -> markers.put(marker.name(), marker));
        var rosterSizes = new LinkedHashMap<ContentId, Integer>();
        var candidates = new ArrayList<SpawnCost>();
        var groups = new LinkedHashMap<ContentId, java.util.Set<ContentId>>();
        for (var object : room.map().getLayers().get("spawns").getObjects()) {
            var marker = markers.get(object.getName());
            var properties = object.getProperties();
            var markerWhere = where + ": spawn '" + object.getName() + "'";
            if (marker == null) {
                if (properties.containsKey("spawnCost")) throw failure(markerWhere, "spawnCost requires an encounter");
                continue;
            }
            int cost = integer(markerWhere, properties, "spawnCost", ThreatTiers.STANDARD_ENEMY_COST, 1, Integer.MAX_VALUE);
            rosterSizes.putIfAbsent(marker.encounter(), content.encounter(marker.encounter()).orElseThrow().enemies().size());
            candidates.add(new SpawnCost(marker.encounter(), marker.requiresOutcome(), cost));
            if (marker.requiresOutcome() != null) {
                var parent = ChoiceOutcomes.parent(marker.requiresOutcome()).orElseThrow();
                groups.computeIfAbsent(parent, key -> new java.util.LinkedHashSet<>()).add(marker.requiresOutcome());
            }
        }
        // Uncommitted outcomes are dominated by choosing any existing option: conditions only add markers.
        int combinations = 1;
        var choices = new ArrayList<List<ContentId>>();
        for (var group : groups.values()) {
            if (group.size() > MAX_OUTCOME_COMBINATIONS / combinations) {
                throw failure(where, "too many encounter outcome combinations (maximum " + MAX_OUTCOME_COMBINATIONS + ")");
            }
            if (group.size() > 1) choices.add(List.copyOf(group));
            combinations *= group.size();
        }
        var unconditional = new HashSet<ContentId>();
        groups.values().stream().filter(group -> group.size() == 1).forEach(unconditional::addAll);
        for (int i = 0; i < combinations; i++) {
            var selected = new HashSet<>(unconditional);
            int options = i;
            for (var choice : choices) {
                selected.add(choice.get(options % choice.size()));
                options /= choice.size();
            }
            var load = worstCase(candidates, rosterSizes, selected);
            var outcomeLabel = selected.isEmpty() ? "" : " for outcomes " + selected.stream()
                .map(ContentId::value).sorted().toList();
            var errors = new ArrayList<String>();
            if (load.cost() > tier.encounterBudget()) {
                errors.add("spawn cost " + load.cost() + " exceeds tier " + tier.level() + " budget " + tier.encounterBudget());
            }
            if (load.attackers() > effectiveLimit) {
                errors.add("simultaneous attackers " + load.attackers() + " exceeds limit " + effectiveLimit);
            }
            if (!errors.isEmpty()) throw failure(where, String.join("; ", errors) + outcomeLabel);
        }
    }

    private static Load worstCase(List<SpawnCost> candidates, Map<ContentId, Integer> sizes,
                                  java.util.Set<ContentId> outcomes) {
        var buckets = new LinkedHashMap<ContentId, List<Integer>>();
        for (var spawn : candidates) {
            if (spawn.outcome() == null || outcomes.contains(spawn.outcome())) {
                buckets.computeIfAbsent(spawn.encounter(), key -> new ArrayList<>()).add(spawn.cost());
            }
        }
        int count = 0;
        long cost = 0;
        for (var entry : buckets.entrySet()) {
            var costs = entry.getValue();
            costs.sort(Comparator.reverseOrder());
            int groupSize = Math.min(sizes.get(entry.getKey()), costs.size());
            count += groupSize;
            for (int i = 0; i < groupSize; i++) cost += costs.get(i);
        }
        return new Load(count, cost);
    }

    private static void validateHazards(String where, RoomMap room) {
        var layer = room.map().getLayers().get(HAZARD_LAYER);
        if (layer == null) return;
        if (layer instanceof TiledMapTileLayer) throw failure(where, HAZARD_LAYER + " must be an object layer");
        var common = new ArrayList<Hazard>();
        var phases = new LinkedHashMap<String, List<Hazard>>();
        var names = new HashSet<String>();
        for (var object : layer.getObjects()) {
            String name = object.getName();
            if (!(object instanceof RectangleMapObject rectangle) || name == null || name.isBlank() || !names.add(name)) {
                throw failure(where, HAZARD_LAYER + " requires uniquely named, axis-aligned rectangles");
            }
            var property = object.getProperties().get("rotation");
            if (property != null && (!(property instanceof Number angle) || angle.doubleValue() != 0)) {
                throw failure(where, "blocking hazard '" + name + "' must not be rotated");
            }
            var r = rectangle.getRectangle();
            if (!(r.x >= 0 && r.y >= 0 && r.width > 0 && r.height > 0
                && r.x + r.width <= room.width() && r.y + r.height <= room.height())) {
                throw failure(where, "blocking hazard '" + name + "' must have positive area within the room");
            }
            var hazard = new Hazard(name, new RoomMap.Box(r.x, r.y, r.width, r.height));
            var phase = object.getProperties().get("phase");
            if (phase == null) common.add(hazard);
            else if (phase instanceof String value && value.matches("[a-z][a-z0-9_-]*")) {
                phases.computeIfAbsent(value, key -> new ArrayList<>()).add(hazard);
            } else throw failure(where, "blocking hazard '" + name + "' phase must be a lowercase text ID");
        }
        if (common.isEmpty() && phases.isEmpty()) return;
        var refuge = room.spawns().get(REFUGE);
        if (refuge == null || refuge.equals(room.player())) {
            throw failure(where, "blocking hazards require a separate spawn named '" + REFUGE + "'");
        }
        if (!reachable(where, room, refuge, room.collision())) {
            throw failure(where, "player spawn cannot reach '" + REFUGE + "' before hazards activate");
        }
        if (phases.isEmpty()) verifyPhase(where, room, refuge, "always", common, List.of());
        phases.forEach((phase, hazards) -> verifyPhase(where, room, refuge, phase, common, hazards));
    }

    private static void verifyPhase(String where, RoomMap room, RoomMap.Spawn refuge, String phase,
                                    List<Hazard> common, List<Hazard> hazards) {
        var solids = new ArrayList<>(room.collision());
        var names = new ArrayList<String>();
        for (var group : List.of(common, hazards)) {
            for (var hazard : group) {
                solids.add(hazard.bounds());
                names.add(hazard.name());
            }
        }
        if (!reachable(where, room, refuge, solids)) {
            throw failure(where, "blocking hazards " + names + " in phase '" + phase
                + "' leave no player-footprint route to '" + REFUGE + "'");
        }
    }

    private static boolean reachable(String where, RoomMap room, RoomMap.Spawn goal, List<RoomMap.Box> solids) {
        var start = room.player();
        var foot = new FootCollision(room.width(), room.height(), solids);
        if (!foot.canStand(start.x(), start.y()) || !foot.canStand(goal.x(), goal.y())) return false;
        // Collision changes only at expanded rectangle edges. Include the edges plus a point in each free slab;
        // unlike a tile raster, this preserves off-grid passages and exactly fitting openings.
        var xs = axis(room.width(), FootCollision.WIDTH / 2.0, solids, start.x(), goal.x(), true);
        var ys = axis(room.height(), FootCollision.HEIGHT / 2.0, solids, start.y(), goal.y(), false);
        if ((long) xs.size() * ys.size() > MAX_ROUTE_POINTS) {
            throw failure(where, "blocking hazard route exceeds validation grid limit " + MAX_ROUTE_POINTS);
        }
        int width = xs.size();
        var queue = new ArrayDeque<Integer>();
        var seen = new boolean[width * ys.size()];
        int startNode = ys.indexOf((double) start.y()) * width + xs.indexOf((double) start.x());
        int goalNode = ys.indexOf((double) goal.y()) * width + xs.indexOf((double) goal.x());
        queue.add(startNode);
        seen[startNode] = true;
        while (!queue.isEmpty()) {
            int node = queue.removeFirst();
            if (node == goalNode) return true;
            int x = node % width, y = node / width;
            if (x + 1 < width) visit(xs, ys, foot, queue, seen, x, y, x + 1, y);
            if (x > 0) visit(xs, ys, foot, queue, seen, x, y, x - 1, y);
            if (y + 1 < ys.size()) visit(xs, ys, foot, queue, seen, x, y, x, y + 1);
            if (y > 0) visit(xs, ys, foot, queue, seen, x, y, x, y - 1);
        }
        return false;
    }

    private static List<Double> axis(double length, double half, List<RoomMap.Box> solids,
                                    double start, double goal, boolean horizontal) {
        var cuts = new TreeSet<Double>();
        cuts.add(half);
        cuts.add(length - half);
        cuts.add(start);
        cuts.add(goal);
        for (var solid : solids) {
            double min = horizontal ? solid.x() : solid.y();
            double max = min + (horizontal ? solid.width() : solid.height());
            cuts.add(Math.max(half, Math.min(min - half, length - half)));
            cuts.add(Math.max(half, Math.min(max + half, length - half)));
        }
        var points = new ArrayList<Double>();
        for (double cut : cuts) {
            if (!points.isEmpty()) {
                double previous = points.get(points.size() - 1);
                points.add(previous + (cut - previous) / 2);
            }
            points.add(cut);
        }
        return points;
    }

    private static void visit(List<Double> xs, List<Double> ys, FootCollision foot, ArrayDeque<Integer> queue,
                              boolean[] seen, int x, int y, int nx, int ny) {
        int next = ny * xs.size() + nx;
        if (seen[next]) return;
        double toX = xs.get(nx), toY = ys.get(ny);
        if (!foot.canStand(toX, toY)) return;
        double fromX = xs.get(x), fromY = ys.get(y);
        var reached = foot.move(fromX, fromY, toX - fromX, toY - fromY);
        if (Math.abs(reached.x() - toX) <= 1e-8 && Math.abs(reached.y() - toY) <= 1e-8) {
            seen[next] = true;
            queue.addLast(next);
        }
    }

    private static int integer(String where, MapProperties props, String key, int fallback, int min, int max) {
        if (!props.containsKey(key)) return fallback;
        if (props.get(key) instanceof Integer value && value >= min && value <= max) return value;
        throw failure(where, key + " must be a Tiled integer from " + min + " to " + max);
    }

    private static IllegalArgumentException failure(String where, String reason) {
        return new IllegalArgumentException(where + ": " + reason);
    }
}

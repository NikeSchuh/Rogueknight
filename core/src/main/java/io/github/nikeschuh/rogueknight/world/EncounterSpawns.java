package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentCatalog.Enemy;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.simulation.RunRandom;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Predicate;

/** Resolves authored Tiled markers to a deterministic, collision-safe spawn plan. */
public final class EncounterSpawns {
    public record Marker(String name, ContentId encounter, RoomMap.Spawn feet, ContentId requiresOutcome) {
        public boolean enabled(Predicate<ContentId> choice) { return requiresOutcome == null || choice.test(requiresOutcome); }
    }
    public record Placement(int markerIndex, Marker marker, Enemy enemy) {}

    private EncounterSpawns() {}

    public static void validate(RoomMap room, ContentCatalog content) {
        for (var marker : room.encounterMarkers()) {
            if (content.encounter(marker.encounter()).isEmpty()) {
                throw new IllegalArgumentException(room.source() + ": spawn '" + marker.name()
                    + "' references unknown encounter '" + marker.encounter() + "'");
            }
        }
    }

    public static List<Placement> plan(RoomMap room, ContentId roomId, RoomMap.Spawn arrival,
                                       long seed, ContentCatalog content) {
        return plan(room, roomId, arrival, seed, content, ignored -> false);
    }

    public static List<Placement> plan(RoomMap room, ContentId roomId, RoomMap.Spawn arrival,
                                       long seed, ContentCatalog content, Predicate<ContentId> outcome) {
        return plan(room, roomId, arrival, seed, content, outcome, room.enemyCap());
    }

    public static List<Placement> plan(RoomMap room, ContentId roomId, RoomMap.Spawn arrival,
                                       long seed, ContentCatalog content, Predicate<ContentId> outcome,
                                       ThreatTiers.Tier threat) {
        return plan(room, roomId, arrival, seed, content, outcome, threat.encounterLimit(room.enemyCap()));
    }

    private static List<Placement> plan(RoomMap room, ContentId roomId, RoomMap.Spawn arrival,
                                        long seed, ContentCatalog content, Predicate<ContentId> outcome, int limit) {
        validate(room, content);
        if (limit == 0) return List.of();
        var random = new RunRandom(seed ^ roomId.toString().hashCode());
        var collision = FootCollision.forRoom(room);
        var ordered = room.encounterMarkers().stream().sorted(Comparator.comparing(Marker::name)).toList();
        var groups = new TreeMap<String, List<Integer>>();
        for (int i = 0; i < ordered.size(); i++) {
            var marker = ordered.get(i);
            if (!marker.enabled(outcome)) continue;
            var feet = marker.feet();
            if (Math.hypot(feet.x() - arrival.x(), feet.y() - arrival.y()) <= room.safeArrivalRadius()
                || !collision.canStand(feet.x(), feet.y())) continue;
            groups.computeIfAbsent(marker.encounter().toString(), ignored -> new ArrayList<>()).add(i);
        }
        var placements = new ArrayList<Placement>();
        for (var indices : groups.values()) {
            shuffle(indices, random);
            var members = new ArrayList<>(content.encounter(ordered.get(indices.get(0)).encounter())
                .orElseThrow().enemies());
            shuffle(members, random);
            int member = 0;
            for (int index : indices) {
                if (placements.size() == limit) return List.copyOf(placements);
                if (member == members.size()) break;
                var marker = ordered.get(index);
                if (placements.stream().anyMatch(existing -> overlaps(existing.marker().feet(), marker.feet()))) continue;
                var enemy = content.enemy(members.get(member++)).orElseThrow();
                placements.add(new Placement(index, marker, enemy));
            }
        }
        return List.copyOf(placements);
    }

    private static boolean overlaps(RoomMap.Spawn a, RoomMap.Spawn b) {
        return Math.abs(a.x() - b.x()) < FootCollision.WIDTH
            && Math.abs(a.y() - b.y()) < FootCollision.HEIGHT;
    }

    private static void shuffle(List<?> values, RunRandom random) {
        for (int i = values.size() - 1; i > 0; i--) {
            java.util.Collections.swap(values, i, random.nextEncounterIndex(i + 1));
        }
    }
}

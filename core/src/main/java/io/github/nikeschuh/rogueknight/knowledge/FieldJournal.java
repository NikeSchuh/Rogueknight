package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.SolidOcclusion;
import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Presentation projection: iterate over reached IDs, never over the full catalog. */
public final class FieldJournal {
    public record Entry(ContentId id, String title, String category, String observation, String interpretation,
                        List<String> sources, boolean unread) {}

    private FieldJournal() {}

    public static boolean canObserve(Point player, Point enemy, double left, double bottom, double width, double height,
                                     Iterable<Bounds> solids) {
        return enemy.x() >= left && enemy.x() < left + width && enemy.y() >= bottom && enemy.y() < bottom + height
            && SolidOcclusion.clear(player.x(), player.y(), enemy.x(), enemy.y(), solids);
    }

    public static List<Entry> entries(ContentCatalog catalog, RunProgress progress, Function<ContentId, String> roomName) {
        var result = new ArrayList<Entry>();
        var notes = progress.journal();
        for (var id : progress.discoveries().stream().filter(id -> !BestiaryCounters.bestiaryOnly(id)).toList()) {
            catalog.fact(id).ifPresent(fact -> {
                var category = fact.category().name().toLowerCase(java.util.Locale.ROOT);
                result.add(new Entry(id, fact.name(), Character.toUpperCase(category.charAt(0)) + category.substring(1),
                    fact.observation(), fact.interpretation().orElse(""), sourceLocations(catalog, notes, fact, roomName),
                    !notes.read().contains(id)));
            });
        }
        notes.enemies().forEach((id, room) -> catalog.enemy(id).ifPresent(enemy -> {
            var learned = BestiaryCounters.revealed(catalog, progress, id);
            var locations = new ArrayList<String>();
            locations.add("First sighting | " + roomName.apply(room));
            learned.ifPresent(counter -> locations.addAll(sourceLocations(catalog, notes, counter, roomName)));
            result.add(new Entry(id, enemy.name(), "Enemies", learned.map(FactRecord::observation)
                .orElse("You have encountered this enemy."), "", List.copyOf(locations), !notes.read().contains(id)));
        }));
        result.sort(Comparator.comparing(Entry::category).thenComparing(Entry::title).thenComparing(e -> e.id().value()));
        return List.copyOf(result);
    }
    private static List<String> sourceLocations(ContentCatalog catalog, JournalNotes notes, FactRecord fact,
                                                Function<ContentId, String> roomName) {
        var locations = notes.sources().getOrDefault(fact.id(), java.util.Map.of());
        return fact.sources().stream().filter(locations::containsKey).flatMap(source ->
            catalog.factSource(source).stream().map(info -> info.name() + " | " + roomName.apply(locations.get(source)))).toList();
    }
}

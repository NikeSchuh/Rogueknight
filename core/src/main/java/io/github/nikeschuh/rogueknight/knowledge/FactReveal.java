package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import java.util.List;

/** Evidence lookups are by source; run progress and autosaves are keyed by fact. */
public record FactReveal(FactSource source, List<FactRecord> knownHere, List<FactRecord> discovered) {
    public FactReveal {
        knownHere = List.copyOf(knownHere);
        discovered = List.copyOf(discovered);
    }

    public static FactReveal inspect(ContentCatalog catalog, RunProgress progress, ContentId sourceId) {
        return inspect(catalog, progress, sourceId, null);
    }

    public static FactReveal inspect(ContentCatalog catalog, RunProgress progress, ContentId sourceId, ContentId room) {
        var source = catalog.factSource(sourceId).orElseThrow(() -> new IllegalArgumentException("Unknown fact source " + sourceId));
        var entries = catalog.factsFrom(sourceId);
        return new FactReveal(source, entries, entries.stream().filter(fact -> room == null
            ? progress.discover(fact.id()) : progress.observeFact(fact.id(), sourceId, room)).toList());
    }
}

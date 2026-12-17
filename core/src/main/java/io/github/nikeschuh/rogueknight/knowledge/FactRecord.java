package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.content.ContentId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** One journal entry regardless of the number of sources that can reveal it. */
public record FactRecord(ContentId id, String name, List<ContentId> sources, String observation,
                         Optional<String> interpretation, Category category) {
    public enum Category { WORLD, COMBAT, PEOPLE, OATHS }

    public FactRecord {
        Objects.requireNonNull(id, "fact ID");
        Objects.requireNonNull(category, "journal category");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Expected a fact name");
        if (observation == null || observation.isBlank()) throw new IllegalArgumentException("Expected an observation");
        sources = List.copyOf(sources);
        if (sources.isEmpty() || Set.copyOf(sources).size() != sources.size()) {
            throw new IllegalArgumentException("Expected one or more distinct sources");
        }
        Objects.requireNonNull(interpretation, "interpretation");
        if (interpretation.isPresent() && interpretation.get().isBlank()) {
            throw new IllegalArgumentException("An interpretation, when present, must not be blank");
        }
    }
}

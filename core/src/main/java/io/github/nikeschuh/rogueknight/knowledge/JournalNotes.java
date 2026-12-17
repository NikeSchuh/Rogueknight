package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Durable evidence and read state. A legacy fact can exist without recorded evidence. */
public record JournalNotes(Map<ContentId, Map<ContentId, ContentId>> sources,
                           Map<ContentId, ContentId> enemies, Set<ContentId> read) {
    public static final JournalNotes EMPTY = new JournalNotes(Map.of(), Map.of(), Set.of());

    public JournalNotes {
        var copy = new HashMap<ContentId, Map<ContentId, ContentId>>();
        sources.forEach((fact, evidence) -> copy.put(fact, Map.copyOf(evidence)));
        sources = Map.copyOf(copy);
        enemies = Map.copyOf(enemies);
        read = Set.copyOf(read);
    }

    public void validate(Collection<ContentId> facts) {
        if (!facts.containsAll(sources.keySet())
            || read.stream().anyMatch(id -> !facts.contains(id) && !enemies.containsKey(id))) {
            throw new IllegalArgumentException("journal: evidence or read state for an undiscovered entry");
        }
    }
}

package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Canonical read model for durable, mutually exclusive choice outcomes. */
public final class ChoiceOutcomes implements Predicate<ContentId> {
    private final Map<ContentId, ContentId> chosen;

    private ChoiceOutcomes(Map<ContentId, ContentId> chosen) { this.chosen = Map.copyOf(chosen); }

    public static ChoiceOutcomes from(Map<ContentId, Boolean> flags) {
        var selected = new HashMap<ContentId, ContentId>();
        var conflicts = new HashSet<ContentId>();
        flags.forEach((id, enabled) -> {
            if (!Boolean.TRUE.equals(enabled)) return;
            parent(id).filter(group -> Boolean.TRUE.equals(flags.get(group))).ifPresent(group -> {
                if (selected.putIfAbsent(group, id) != null) conflicts.add(group);
            });
        });
        // An imported ambiguous group has no trustworthy answer. Do not unlock either branch.
        conflicts.forEach(selected::remove);
        return new ChoiceOutcomes(selected);
    }

    public static Optional<ContentId> parent(ContentId option) {
        if (option == null) return Optional.empty();
        String id = option.value();
        int section = id.indexOf(":choice/");
        int slash = id.lastIndexOf('/');
        return section >= 0 && slash > section + ":choice".length()
            ? Optional.of(new ContentId(id.substring(0, slash))) : Optional.empty();
    }

    public Optional<ContentId> selected(ContentId choice) { return Optional.ofNullable(chosen.get(choice)); }

    @Override public boolean test(ContentId option) {
        return parent(option).map(group -> option.equals(chosen.get(group))).orElse(false);
    }
}

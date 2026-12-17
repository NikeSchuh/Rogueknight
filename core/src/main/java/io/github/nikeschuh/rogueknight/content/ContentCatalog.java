package io.github.nikeschuh.rogueknight.content;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record ContentCatalog(Map<ContentId, Enemy> enemies, Map<ContentId, Encounter> encounters) {
    public ContentCatalog {
        enemies = Map.copyOf(enemies);
        encounters = Map.copyOf(encounters);
    }

    public Optional<Enemy> enemy(ContentId id) {
        return Optional.ofNullable(enemies.get(id));
    }

    public Optional<Encounter> encounter(ContentId id) {
        return Optional.ofNullable(encounters.get(id));
    }

    public record Enemy(ContentId id, String name, int maxHealth) {}

    public record Encounter(ContentId id, String name, List<ContentId> enemies) {
        public Encounter {
            enemies = List.copyOf(enemies);
        }
    }
}

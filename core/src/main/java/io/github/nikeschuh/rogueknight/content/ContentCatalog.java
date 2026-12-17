package io.github.nikeschuh.rogueknight.content;

import io.github.nikeschuh.rogueknight.knowledge.FactRecord;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode;
import io.github.nikeschuh.rogueknight.knowledge.FactSource;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;


public record ContentCatalog(Map<ContentId, Enemy> enemies, Map<ContentId, Encounter> encounters,
                             Map<ContentId, FactRecord> facts, Map<ContentId, FactSource> factSources,
                             Map<ContentId, DialogueNode.Speaker> speakers, Map<ContentId, DialogueNode> dialogueNodes) {
    public ContentCatalog {
        enemies = Map.copyOf(enemies);
        encounters = Map.copyOf(encounters);
        facts = Map.copyOf(facts);
        factSources = Map.copyOf(factSources);
        speakers = Map.copyOf(speakers);
        dialogueNodes = Map.copyOf(dialogueNodes);
    }

    public Optional<DialogueNode.Speaker> speaker(ContentId id) { return Optional.ofNullable(speakers.get(id)); }
    public Optional<DialogueNode> dialogueNode(ContentId id) { return Optional.ofNullable(dialogueNodes.get(id)); }

    public Optional<Enemy> enemy(ContentId id) {
        return Optional.ofNullable(enemies.get(id));
    }

    public Optional<Encounter> encounter(ContentId id) {
        return Optional.ofNullable(encounters.get(id));
    }

    public Optional<FactRecord> fact(ContentId id) { return Optional.ofNullable(facts.get(id)); }
    public Optional<FactSource> factSource(ContentId id) { return Optional.ofNullable(factSources.get(id)); }

    public List<FactRecord> factsFrom(ContentId source) {
        return facts.values().stream().filter(fact -> fact.sources().contains(source))
            .sorted(Comparator.comparing(fact -> fact.id().value())).toList();
    }

    public record Enemy(ContentId id, String name, int maxHealth) {}

    public record Encounter(ContentId id, String name, List<ContentId> enemies) {
        public Encounter {
            enemies = List.copyOf(enemies);
        }
    }
}

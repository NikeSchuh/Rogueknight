package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;

import java.util.Map;
import java.util.Set;

/** Read-only, per-save view for evaluating dialogue. Equipment keys are slots; values are item IDs. */
public record DialogueContext(Set<ContentId> facts, Map<ContentId, Boolean> flags,
                              Map<ContentId, ContentId> equipment) {
    public static final DialogueContext EMPTY = new DialogueContext(Set.of(), Map.of(), Map.of());

    public DialogueContext {
        facts = Set.copyOf(facts);
        flags = Map.copyOf(flags);
        equipment = Map.copyOf(equipment);
    }

    boolean matches(DialogueNode.ConditionKind kind, ContentId id) {
        return switch (kind) {
            case FACT_KNOWN -> facts.contains(id);
            case FLAG_SET -> flags.getOrDefault(id, false);
            case DECISION_MADE -> ChoiceOutcomes.from(flags).test(id);
            case ITEM_EQUIPPED -> equipment.containsValue(id);
        };
    }

    public static boolean isChoice(ContentId id) { return id.value().contains(":choice/"); }
}

package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Authored dialogue data. Resolving a reply or fallback never applies effects implicitly. */
public record DialogueNode(ContentId id, String name, ContentId speaker, String text,
                           List<Reply> replies, List<Effect> effects, Destination fallback, ContentId choiceId) {
    public DialogueNode {
        Objects.requireNonNull(id, "node ID");
        Objects.requireNonNull(speaker, "speaker ID");
        requireText(name, "name");
        requireText(text, "text");
        replies = List.copyOf(replies);
        effects = List.copyOf(effects);
        Objects.requireNonNull(fallback, "fallback");
        if (!DialogueContext.isChoice(Objects.requireNonNull(choiceId, "choice ID"))) {
            throw new IllegalArgumentException("Expected a choice ID");
        }
    }

    public ContentId optionId(Reply reply) {
        return new ContentId(choiceId.value() + "/" + reply.id());
    }

    public static ContentId derivedChoiceId(ContentId nodeId) { return scoped(nodeId, "choice/dialogue/"); }

    public static ContentId entryEffectId(ContentId nodeId) { return scoped(nodeId, "dialogue-visit/"); }

    private static ContentId scoped(ContentId id, String path) {
        var parts = id.value().split(":", 2);
        return new ContentId(parts[0] + ":" + path + parts[1]);
    }

    public record Speaker(ContentId id, String name) {
        public Speaker {
            Objects.requireNonNull(id, "speaker ID");
            requireText(name, "speaker name");
        }
    }

    public record Destination(Optional<ContentId> next) {
        public Destination { Objects.requireNonNull(next); }
        public static Destination end() { return new Destination(Optional.empty()); }
        public static Destination to(ContentId id) { return new Destination(Optional.of(id)); }
    }

    public enum ConditionKind { FACT_KNOWN, FLAG_SET, DECISION_MADE, ITEM_EQUIPPED }
    public record Condition(ConditionKind kind, ContentId id, boolean expected) {
        public Condition {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(id);
        }
        public boolean matches(DialogueContext context) {
            return context.matches(kind, id) == expected;
        }
    }

    public enum EffectKind { SET_FLAG, CLEAR_FLAG, REVEAL_FACT }
    public record Effect(EffectKind kind, ContentId id) {
        public Effect {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(id);
        }
    }

    public record Reply(String id, String text, List<Condition> conditions, List<Effect> effects, Destination target) {
        public Reply {
            if (id == null || !id.matches("[a-z][a-z0-9_-]*")) throw new IllegalArgumentException("Invalid local reply ID");
            requireText(text, "reply text");
            conditions = List.copyOf(conditions);
            effects = List.copyOf(effects);
            Objects.requireNonNull(target, "reply target");
        }

        public boolean available(DialogueContext context) {
            return conditions.stream().allMatch(condition -> condition.matches(context));
        }
    }

    public List<Reply> availableReplies(DialogueContext context) {
        return replies.stream().filter(reply -> reply.available(context)).toList();
    }

    public Optional<Destination> fallbackIfNoReplies(DialogueContext context) {
        return replies.stream().noneMatch(reply -> reply.available(context)) ? Optional.of(fallback) : Optional.empty();
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
    }
}

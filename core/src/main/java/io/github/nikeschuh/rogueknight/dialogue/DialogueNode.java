package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/** Authored dialogue data. Resolving a reply or fallback never applies effects implicitly. */
public record DialogueNode(ContentId id, String name, ContentId speaker, String text,
                           List<Reply> replies, List<Effect> effects, Destination fallback) {
    public DialogueNode {
        Objects.requireNonNull(id, "node ID");
        Objects.requireNonNull(speaker, "speaker ID");
        requireText(name, "name");
        requireText(text, "text");
        replies = List.copyOf(replies);
        effects = List.copyOf(effects);
        Objects.requireNonNull(fallback, "fallback");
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

    public enum ConditionKind { FACT_KNOWN, FLAG_SET }
    public record Condition(ConditionKind kind, ContentId id, boolean expected) {
        public Condition {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(id);
        }
        public boolean matches(Predicate<ContentId> knownFact, Predicate<ContentId> flag) {
            return (kind == ConditionKind.FACT_KNOWN ? knownFact.test(id) : flag.test(id)) == expected;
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

        public boolean available(Predicate<ContentId> knownFact, Predicate<ContentId> flag) {
            return conditions.stream().allMatch(condition -> condition.matches(knownFact, flag));
        }
    }

    public List<Reply> availableReplies(Predicate<ContentId> knownFact, Predicate<ContentId> flag) {
        return replies.stream().filter(reply -> reply.available(knownFact, flag)).toList();
    }

    public Optional<Destination> fallbackIfNoReplies(Predicate<ContentId> knownFact, Predicate<ContentId> flag) {
        return replies.stream().noneMatch(reply -> reply.available(knownFact, flag))
            ? Optional.of(fallback) : Optional.empty();
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
    }
}

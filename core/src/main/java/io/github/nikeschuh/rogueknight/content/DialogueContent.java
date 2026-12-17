package io.github.nikeschuh.rogueknight.content;

import com.badlogic.gdx.utils.JsonValue;
import io.github.nikeschuh.rogueknight.content.ContentLoader.Location;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode;
import io.github.nikeschuh.rogueknight.dialogue.DialogueContext;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static io.github.nikeschuh.rogueknight.content.ContentLoader.id;
import static io.github.nikeschuh.rogueknight.content.ContentLoader.string;

/** Schema and post-load reference checks for catalog dialogue. */
final class DialogueContent {
    private DialogueContent() {}

    static DialogueNode read(JsonValue record, Location location, ContentId id, String name) {
        fields(record, location, "node", Set.of("type", "id", "name", "speaker", "text", "replies", "effects", "fallback", "choiceId"));
        var replies = new ArrayList<Reply>();
        var ids = new HashSet<String>();
        for (var entry : array(record, "replies", location, "replies")) {
            String path = "replies[" + replies.size() + "]";
            fields(entry, location, path, Set.of("id", "text", "conditions", "effects", "target"));
            String localId = string(entry.get("id"), location, path + ".id");
            if (!localId.matches("[a-z][a-z0-9_-]*")) throw location.error(path + ".id: invalid local reply ID");
            if (!ids.add(localId)) throw location.error(path + ".id: duplicate reply '" + localId + "'");
            replies.add(new Reply(localId, string(entry.get("text"), location, path + ".text"),
                conditions(entry, location, path + ".conditions"), effects(entry, location, path + ".effects"),
                target(entry.get("target"), location, path + ".target")));
        }
        var field = record.get("choiceId");
        var choice = field == null ? DialogueNode.derivedChoiceId(id) : id(field, location, "choiceId");
        if (!DialogueContext.isChoice(choice)) throw location.error("choiceId must name a choice");
        return new DialogueNode(id, name, id(record.get("speaker"), location, "speaker"),
            string(record.get("text"), location, "text"), replies, effects(record, location, "effects"),
            target(record.get("fallback"), location, "fallback"), choice);
    }

    static void validate(Map<ContentId, DialogueNode> nodes, Set<ContentId> speakers, Set<ContentId> facts,
                         Set<ContentId> flags, Set<ContentId> externalOutcomes, Map<ContentId, Location> locations) {
        var choiceKeys = new java.util.HashMap<ContentId, Location>();
        var outcomes = new HashSet<>(externalOutcomes);
        for (var external : externalOutcomes) choiceKeys.put(external, locations.get(external));
        for (var node : nodes.values()) {
            var location = locations.get(node.id());
            if (!node.replies().isEmpty()) uniqueChoiceKey(choiceKeys, node.choiceId(), location);
            for (var reply : node.replies()) {
                var option = node.optionId(reply);
                uniqueChoiceKey(choiceKeys, option, location);
                outcomes.add(option);
            }
        }
        for (var node : nodes.values()) {
            var location = locations.get(node.id());
            reference(speakers, node.speaker(), "speaker", location);
            node.fallback().next().ifPresent(next -> reference(nodes.keySet(), next, "fallback", location));
            validateEffects(node.effects(), facts, flags, "effects", location);
            for (var reply : node.replies()) {
                String path = "reply '" + reply.id() + "'";
                reply.target().next().ifPresent(next -> reference(nodes.keySet(), next, path + ".target", location));
                validateConditions(reply.conditions(), facts, flags, outcomes, path, location);
                validateEffects(reply.effects(), facts, flags, path + ".effects", location);
            }
        }
        DialogueGraphValidation.validate(nodes, locations);
    }

    private static void validateConditions(List<Condition> conditions, Set<ContentId> facts, Set<ContentId> flags,
                                           Set<ContentId> outcomes, String path, Location location) {
        record Check(ConditionKind kind, ContentId id) {}
        var required = new java.util.HashMap<Check, Boolean>();
        var positiveOutcomes = new java.util.HashMap<ContentId, ContentId>();
        for (var condition : conditions) {
            var check = new Check(condition.kind(), condition.id());
            var first = required.putIfAbsent(check, condition.expected());
            if (first != null && first != condition.expected()) {
                throw location.error(path + ".conditions: contradictory tests for '" + condition.id() + "'");
            }
            switch (condition.kind()) {
                case FACT_KNOWN -> reference(facts, condition.id(), path + ".conditions fact", location);
                case FLAG_SET -> declared(flags, condition.id(), path + ".conditions", "flag", location);
                case DECISION_MADE -> {
                    declared(outcomes, condition.id(), path + ".conditions", "choice outcome", location);
                    if (condition.expected()) {
                        var parent = ChoiceOutcomes.parent(condition.id()).orElseThrow();
                        var previous = positiveOutcomes.putIfAbsent(parent, condition.id());
                        if (previous != null && !previous.equals(condition.id())) {
                            throw location.error(path + ".conditions: mutually exclusive outcomes for '" + parent + "'");
                        }
                    }
                }
                case ITEM_EQUIPPED -> { /* Item IDs are owned by the equipment system. */ }
            }
        }
    }

    private static void declared(Set<ContentId> ids, ContentId id, String path, String kind, Location location) {
        if (!ids.contains(id)) throw location.error(path + ": undeclared " + kind + " '" + id + "'");
    }

    private static void uniqueChoiceKey(Map<ContentId, Location> keys, ContentId key, Location location) {
        var existing = keys.putIfAbsent(key, location);
        if (existing != null) throw location.error("duplicate choice key '" + key + "'; first defined in " + existing);
    }

    private static void validateEffects(List<Effect> effects, Set<ContentId> facts, Set<ContentId> flags, String path, Location location) {
        for (var effect : effects) {
            if (effect.kind() == EffectKind.REVEAL_FACT) reference(facts, effect.id(), path + " fact", location);
            else if (DialogueContext.isChoice(effect.id()) || effect.id().value().contains(":dialogue-visit/")) {
                throw location.error(path + ": cannot mutate a reserved choice or dialogue receipt ID");
            } else declared(flags, effect.id(), path, "flag", location);
        }
    }

    private static void reference(Set<ContentId> known, ContentId target, String path, Location location) {
        if (!known.contains(target)) throw location.error(path + ": unresolved or wrong-type reference '" + target + "'");
    }

    private static List<Condition> conditions(JsonValue reply, Location location, String path) {
        var conditions = new ArrayList<Condition>();
        for (var entry : array(reply, "conditions", location, path)) {
            var at = path + "[" + conditions.size() + "]";
            fields(entry, location, at, Set.of("kind", "id", "expected"));
            var expected = entry.get("expected");
            if (expected != null && !expected.isBoolean()) throw location.error(at + ".expected must be boolean");
            var kind = kind(ConditionKind.class, entry.get("kind"), location, at);
            var target = id(entry.get("id"), location, at + ".id");
            if (kind == ConditionKind.DECISION_MADE && ChoiceOutcomes.parent(target).isEmpty()) {
                throw location.error(at + ".id must be an outcome ID beneath its choice");
            }
            conditions.add(new Condition(kind, target, expected == null || expected.asBoolean()));
        }
        return conditions;
    }

    private static List<Effect> effects(JsonValue owner, Location location, String path) {
        var effects = new ArrayList<Effect>();
        for (var entry : array(owner, "effects", location, path)) {
            var at = path + "[" + effects.size() + "]";
            fields(entry, location, at, Set.of("kind", "id"));
            effects.add(new Effect(kind(EffectKind.class, entry.get("kind"), location, at),
                id(entry.get("id"), location, at + ".id")));
        }
        return effects;
    }

    private static <T extends Enum<T>> T kind(Class<T> type, JsonValue value, Location location, String path) {
        String kind = string(value, location, path + ".kind");
        try { return Enum.valueOf(type, kind.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException error) { throw location.error(path + ": unknown kind '" + kind + "'"); }
    }

    private static Destination target(JsonValue value, Location location, String path) {
        return string(value, location, path).equals("end") ? Destination.end() : Destination.to(id(value, location, path));
    }

    private static Iterable<JsonValue> array(JsonValue owner, String name, Location location, String path) {
        var value = owner.get(name);
        if (value == null) return List.of();
        if (!value.isArray()) throw location.error(path + " must be an array");
        return value;
    }

    private static void fields(JsonValue object, Location location, String path, Set<String> allowed) {
        if (!object.isObject()) throw location.error(path + " must be an object");
        var seen = new HashSet<String>();
        for (var field : object) {
            if (!allowed.contains(field.name()) || !seen.add(field.name())) {
                throw location.error(path + ": unexpected or repeated field '" + field.name() + "'");
            }
        }
    }
}

package io.github.nikeschuh.rogueknight.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import io.github.nikeschuh.rogueknight.content.ContentCatalog.Encounter;
import io.github.nikeschuh.rogueknight.content.ContentCatalog.Enemy;

import io.github.nikeschuh.rogueknight.knowledge.FactRecord;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;
import io.github.nikeschuh.rogueknight.knowledge.FactSource;
import java.util.Locale;
import java.util.Optional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class ContentLoader {
    private static final String MANIFEST = "content/catalog.json";

    public record Source(String file, String json) {}

    record Location(String file, String record, int index) {
        IllegalArgumentException error(String detail) {
            return new IllegalArgumentException(this + ": " + detail);
        }

        @Override public String toString() {
            return file + " record '" + record + "' (#" + index + ")";
        }
    }

    private ContentLoader() {}

    public static ContentCatalog loadBundled() {
        var index = parse(readResource(MANIFEST));
        if (index == null || !index.isArray()) {
            throw new IllegalArgumentException(MANIFEST + ": expected an array of content file paths");
        }
        var files = new ArrayList<Source>();
        int entry = 0;
        for (var file : index) {
            var location = new Location(MANIFEST, "content file", ++entry);
            var path = string(file, location, "file path");
            if (!path.matches("content/(?:[a-z0-9_-]+/)*[a-z0-9_-]+[.]json") || path.equals(MANIFEST)) {
                throw location.error("invalid content file path '" + path + "'");
            }
            files.add(readResource(path));
        }
        return load(files);
    }

    public static ContentCatalog load(List<Source> files) {
        var definitions = new LinkedHashMap<ContentId, Location>();
        var enemies = new LinkedHashMap<ContentId, Enemy>();
        var encounters = new LinkedHashMap<ContentId, Encounter>();
        var facts = new LinkedHashMap<ContentId, FactRecord>();
        var dialogue = new LinkedHashMap<ContentId, DialogueNode>();
        var flags = new java.util.LinkedHashSet<ContentId>();
        var externalOutcomes = new java.util.LinkedHashSet<ContentId>();
        var speakers = new LinkedHashMap<ContentId, DialogueNode.Speaker>();
        var factSources = new LinkedHashMap<ContentId, FactSource>();
        for (var source : files) {
            var records = parse(source);
            if (records == null || !records.isArray()) {
                throw new IllegalArgumentException(source.file() + ": expected an array of records");
            }
            int index = 0;
            for (var record : records) {
                ++index;
                if (!record.isObject()) {
                    throw new Location(source.file(), "unnamed", index).error("expected an object");
                }
                var nameField = record.get("name");
                var idField = record.get("id");
                var label = nameField != null && nameField.isString() ? nameField.asString()
                    : idField != null && idField.isString() ? idField.asString() : "unnamed";
                var location = new Location(source.file(), label, index);
                var id = id(idField, location, "id");
                var name = string(nameField, location, "name");
                var first = definitions.putIfAbsent(id, location);
                if (first != null) throw location.error("duplicate ID '" + id + "'; first defined in " + first);

                switch (string(record.get("type"), location, "type")) {
                    case "enemy" -> addEnemy(enemies, record, location, id, name);
                    case "encounter" -> encounters.put(id, readEncounter(record, location, id, name));
                    case "fact" -> facts.put(id, readFact(record, location, id, name));
                    case "world-flag" -> {
                        if (!id.value().contains(":flag/")) throw location.error("world-flag ID must use namespace:flag/...");
                        flags.add(id);
                    }
                    case "choice-outcome" -> {
                        if (ChoiceOutcomes.parent(id).isEmpty()) throw location.error("expected a choice outcome ID");
                        externalOutcomes.add(id);
                    }
                    case "dialogue-node" -> dialogue.put(id, DialogueContent.read(record, location, id, name));
                    case "dialogue-speaker" -> speakers.put(id, new DialogueNode.Speaker(id, name));
                    case "fact-source" -> factSources.put(id, new FactSource(id, name));
                    default -> throw location.error("unsupported type '" + record.get("type").asString() + "'");
                }
            }
        }

        for (var encounter : encounters.values()) {
            var location = definitions.get(encounter.id());
            for (int i = 0; i < encounter.enemies().size(); i++) {
                var target = encounter.enemies().get(i);
                if (!enemies.containsKey(target)) {
                    String detail = definitions.containsKey(target)
                        ? "references '" + target + "' but expected an enemy; defined in " + definitions.get(target)
                        : "unresolved enemy reference '" + target + "'";
                    throw location.error("enemies[" + i + "]: " + detail);
                }
            }
        }
        for (var fact : facts.values()) {
            var location = definitions.get(fact.id());
            for (var source : fact.sources()) {
                if (!factSources.containsKey(source)) {
                    String detail = definitions.containsKey(source) ? "expected fact-source for '" + source + "'"
                        : "unresolved fact source '" + source + "'";
                    throw location.error(detail);
                }
            }
        }
        DialogueContent.validate(dialogue, speakers.keySet(), facts.keySet(), flags, externalOutcomes, definitions);
        return new ContentCatalog(enemies, encounters, facts, factSources, speakers, dialogue);
    }

    private static FactRecord readFact(JsonValue record, Location location, ContentId id, String name) {
        var sourceValues = record.get("sources");
        if (sourceValues == null || !sourceValues.isArray() || sourceValues.size == 0) {
            throw location.error("sources must be a non-empty array of namespaced IDs");
        }
        var sources = new java.util.LinkedHashSet<ContentId>();
        for (var entry : sourceValues) {
            var source = id(entry, location, "sources");
            if (!sources.add(source)) throw location.error("duplicate fact source '" + source + "'");
        }
        var categoryText = string(record.get("category"), location, "category");
        FactRecord.Category category;
        try {
            category = FactRecord.Category.valueOf(categoryText.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw location.error("unknown journal category '" + categoryText + "'");
        }
        var interpretation = record.get("interpretation");
        return new FactRecord(id, name, List.copyOf(sources),
            string(record.get("observation"), location, "observation"),
            interpretation == null ? Optional.empty() : Optional.of(string(interpretation, location, "interpretation")),
            category);
    }

    private static void addEnemy(java.util.Map<ContentId, Enemy> enemies, JsonValue record,
                                 Location location, ContentId id, String name) {
        var hp = record.get("maxHealth");
        if (hp == null || !hp.isLong() || hp.asLong() < 1 || hp.asLong() > Integer.MAX_VALUE) {
            throw location.error("maxHealth must be a positive integer");
        }
        enemies.put(id, new Enemy(id, name, hp.asInt()));
    }

    private static Encounter readEncounter(JsonValue record, Location location, ContentId id, String name) {
        var entries = record.get("enemies");
        if (entries == null || !entries.isArray() || entries.size == 0) {
            throw location.error("enemies must be a non-empty array of namespaced IDs");
        }
        var refs = new ArrayList<ContentId>();
        for (var entry : entries) refs.add(id(entry, location, "enemies[" + refs.size() + "]"));
        return new Encounter(id, name, refs);
    }

    static ContentId id(JsonValue value, Location location, String field) {
        var text = string(value, location, field);
        try {
            return new ContentId(text);
        } catch (IllegalArgumentException error) {
            throw location.error(field + ": " + error.getMessage());
        }
    }

    static String string(JsonValue value, Location location, String field) {
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw location.error(field + " must be a non-empty string");
        }
        return value.asString();
    }

    private static JsonValue parse(Source source) {
        try {
            return new JsonReader().parse(source.json());
        } catch (SerializationException error) {
            throw new IllegalArgumentException(source.file() + ": invalid JSON: " + error.getMessage(), error);
        }
    }

    private static Source readResource(String path) {
        try (var stream = ContentLoader.class.getClassLoader().getResourceAsStream(path)) {
            if (stream == null) throw new IllegalArgumentException(path + ": content file not found");
            return new Source(path, new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException error) {
            throw new IllegalArgumentException(path + ": could not read content", error);
        }
    }
}

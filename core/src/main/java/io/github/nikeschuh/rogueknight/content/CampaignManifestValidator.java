package io.github.nikeschuh.rogueknight.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class CampaignManifestValidator {
    public enum Mode { DEVELOPMENT, RELEASE }

    private enum Kind {
        REGION("regions"), ROOM("rooms"), ACTOR("actors");
        final String key;
        Kind(String key) { this.key = key; }
    }

    private record Entry(Kind kind, ContentId id, boolean placeholder, ContentId region,
                         List<ContentId> dependencies, String location) {}

    private CampaignManifestValidator() {}

    public static List<String> validate(String source, String json, Mode mode) {
        final JsonValue root;
        try {
            root = new JsonReader().parse(json);
        } catch (SerializationException error) {
            return List.of(source + ": invalid JSON: " + error.getMessage());
        }
        if (root == null || !root.isObject()) return List.of(source + ": expected a campaign object");

        var errors = new ArrayList<String>();
        var entries = new LinkedHashMap<ContentId, Entry>();
        for (var kind : Kind.values()) readEntries(source, root.get(kind.key), kind, mode, entries, errors);
        for (var entry : entries.values()) validateLinks(entry, entries, errors);
        return List.copyOf(errors);
    }

    private static void readEntries(String source, JsonValue rows, Kind kind, Mode mode,
                                    Map<ContentId, Entry> entries, List<String> errors) {
        if (rows == null || !rows.isArray()) {
            errors.add(source + ": " + kind.key + " must be an array");
            return;
        }

        int index = 0;
        for (var row : rows) {
            String where = source + " " + kind.key + "[" + index++ + "]";
            if (!row.isObject()) {
                errors.add(where + ": expected an object");
                continue;
            }

            var key = id(row.get("id"), where + ".id", errors);
            if (key == null) continue;
            where += " (" + key + ")";
            var marker = row.get("placeholder");
            if (marker != null && !marker.isBoolean()) errors.add(where + ": placeholder must be a boolean");
            boolean placeholder = marker != null && marker.isBoolean() && marker.asBoolean();
            if (placeholder && mode == Mode.RELEASE) errors.add(where + ": placeholder is not allowed in release");

            var owner = kind == Kind.ROOM && (!placeholder || row.has("region"))
                ? id(row.get("region"), where + ".region", errors) : null;
            List<ContentId> dependencies = switch (kind) {
                case REGION -> references(row.get("rooms"), where + ".rooms", placeholder, errors);
                case ROOM -> references(row.get("actors"), where + ".actors", placeholder, errors);
                case ACTOR -> List.of();
            };
            var first = entries.putIfAbsent(key, new Entry(kind, key, placeholder, owner, dependencies, where));
            if (first != null) errors.add(where + ": duplicate ID; first defined at " + first.location());
        }
    }

    private static List<ContentId> references(JsonValue array, String field, boolean placeholder,
                                              List<String> errors) {
        if (array == null && placeholder) return null;
        if (array == null || !array.isArray()) {
            errors.add(field + ": expected an array of namespaced IDs");
            return null;
        }
        var result = new LinkedHashSet<ContentId>();
        int index = 0;
        for (var item : array) {
            var location = field + "[" + index++ + "]";
            var reference = id(item, location, errors);
            if (reference != null && !result.add(reference)) errors.add(location + ": duplicate reference " + reference);
        }
        return List.copyOf(result);
    }

    private static ContentId id(JsonValue value, String field, List<String> errors) {
        if (value == null || !value.isString()) {
            errors.add(field + ": expected a namespaced ID string");
            return null;
        }
        try {
            return new ContentId(value.asString());
        } catch (IllegalArgumentException error) {
            errors.add(field + ": " + error.getMessage());
            return null;
        }
    }

    private static void validateLinks(Entry entry, Map<ContentId, Entry> entries, List<String> errors) {
        switch (entry.kind()) {
            case REGION -> {
                if (entry.dependencies() == null) return;
                for (var roomId : entry.dependencies()) {
                    var room = target(roomId, Kind.ROOM, entry.location() + ".rooms", entries, errors);
                    if (room != null && room.region() != null && !entry.id().equals(room.region())) {
                        errors.add(entry.location() + ".rooms: " + roomId + " belongs to " + room.region());
                    }
                }
            }
            case ROOM -> {
                if (entry.region() != null) {
                    var region = target(entry.region(), Kind.REGION, entry.location() + ".region", entries, errors);
                    if (region != null && region.dependencies() != null && !region.dependencies().contains(entry.id())) {
                        errors.add(entry.location() + ".region: " + region.id() + " does not list this room");
                    }
                }
                if (entry.dependencies() != null) {
                    for (var actor : entry.dependencies()) {
                        target(actor, Kind.ACTOR, entry.location() + ".actors", entries, errors);
                    }
                }
            }
            case ACTOR -> { }
        }
    }

    private static Entry target(ContentId id, Kind expected, String field, Map<ContentId, Entry> entries,
                                List<String> errors) {
        var entry = entries.get(id);
        if (entry == null) {
            errors.add(field + ": unresolved " + expected.name().toLowerCase(java.util.Locale.ROOT) + " ID " + id);
        } else if (entry.kind() != expected) {
            errors.add(field + ": " + id + " has the wrong type; declared at " + entry.location());
        } else return entry;
        return null;
    }
}

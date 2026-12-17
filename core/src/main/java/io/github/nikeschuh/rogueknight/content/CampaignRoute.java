package io.github.nikeschuh.rogueknight.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Canonical campaign order and reserved content IDs, separate from the playable-room manifest. */
public final class CampaignRoute {
    public static final String RESOURCE = "content/campaign-route.json";

    public record Region(ContentId id, String name, ContentId dungeon, ContentId shrine, ContentId boss,
                         Optional<ContentId> next) {}

    private final String source;
    private final ContentId startsAfter;
    private final List<Region> regions;
    private final Map<ContentId, Region> byId;

    private CampaignRoute(String source, ContentId startsAfter, List<Region> regions) {
        this.source = source;
        this.startsAfter = startsAfter;
        this.regions = List.copyOf(regions);
        var index = new LinkedHashMap<ContentId, Region>();
        for (var region : regions) index.put(region.id(), region);
        byId = Map.copyOf(index);
    }

    /** Playable chapter from which the declared route can later be entered. */
    public ContentId startsAfter() { return startsAfter; }
    public List<Region> regions() { return regions; }
    public Optional<Region> region(ContentId id) { return Optional.ofNullable(byId.get(id)); }

    /** A route link alone never means the destination has a playable map. */
    public Optional<Region> nextRegion(ContentId id) {
        return startsAfter.equals(id) ? Optional.of(regions.get(0))
            : region(id).flatMap(Region::next).flatMap(this::region);
    }

    public static CampaignRoute loadDefault() {
        try (var input = CampaignRoute.class.getResourceAsStream("/" + RESOURCE)) {
            if (input == null) throw invalid(RESOURCE, "resource is missing");
            return load(RESOURCE, new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException error) {
            throw new IllegalStateException("Could not read " + RESOURCE, error);
        }
    }

    public static CampaignRoute load(String source, String json) {
        var root = readObject(source, json);
        var version = root.get("version");
        if (version == null || !version.isLong() || version.asLong() != 1L) {
            throw invalid(source + ".version", "expected route schema version 1");
        }
        var startsAfter = id(root.get("startsAfter"), "region", source + ".startsAfter");
        var rows = root.get("regions");
        if (rows == null || !rows.isArray() || rows.isEmpty()) throw invalid(source + ".regions", "expected a nonempty array");

        Set<ContentId> claims = new LinkedHashSet<>();
        claims.add(startsAfter);
        var names = new LinkedHashSet<String>();
        var regions = new ArrayList<Region>();
        int index = 0;
        for (var row : rows) {
            String where = source + " regions[" + index++ + "]";
            if (!row.isObject()) throw invalid(where, "expected a region object");
            var regionId = claimedId(row, "id", "region", where, claims);
            where += " (" + regionId + ")";
            var name = readName(row, where, names);
            var dungeon = claimedId(row, "dungeon", "dungeon", where, claims);
            var shrine = claimedId(row, "shrine", "shrine", where, claims);
            var boss = claimedId(row, "boss", "boss", where, claims);
            var next = row.get("next");
            if (next == null) throw invalid(where + ".next", "expected an explicit region ID or null");
            var nextId = next.isNull() ? Optional.<ContentId>empty() : Optional.of(id(next, "region", where + ".next"));
            regions.add(new Region(regionId, name, dungeon, shrine, boss, nextId));
        }
        verifyForwardLinks(source, regions);
        return new CampaignRoute(source, startsAfter, regions);
    }

    /** Check the boundary with the validated playable manifest, without treating reservations as assets. */
    public void verifyPlayablePredecessor(String manifestSource, String manifestJson) {
        var manifest = readObject(manifestSource, manifestJson);
        var regions = manifest.get("regions");
        var rooms = manifest.get("rooms");
        if (regions != null && regions.isArray() && rooms != null && rooms.isArray()) {
            for (var region : regions) {
                if (!concreteRecord(region) || !hasValue(region.get("id"), startsAfter.value())) continue;
                var members = region.get("rooms");
                if (members == null || !members.isArray()) continue;
                var memberIds = new LinkedHashSet<String>();
                for (var member : members) if (member.isString()) memberIds.add(member.asString());
                for (var room : rooms) {
                    if (!concreteRecord(room) || !hasValue(room.get("region"), startsAfter.value())) continue;
                    var roomId = room.get("id");
                    if (roomId != null && roomId.isString() && memberIds.contains(roomId.asString())) return;
                }
            }
        }
        throw invalid(source + ".startsAfter", startsAfter + " has no playable room in " + manifestSource);
    }

    private static boolean concreteRecord(JsonValue row) {
        if (!row.isObject()) return false;
        var placeholder = row.get("placeholder");
        return placeholder == null || placeholder.isBoolean() && !placeholder.asBoolean();
    }

    private static boolean hasValue(JsonValue value, String expected) {
        return value != null && value.isString() && value.asString().equals(expected);
    }

    private static void verifyForwardLinks(String source, List<Region> regions) {
        for (int i = 0; i < regions.size(); i++) {
            var region = regions.get(i);
            boolean finalStop = i == regions.size() - 1;
            var expected = finalStop ? Optional.<ContentId>empty() : Optional.of(regions.get(i + 1).id());
            if (!expected.equals(region.next())) {
                String wanted = expected.map(ContentId::value).orElse("null at the final stop");
                throw invalid(source + " regions[" + i + "] (" + region.id() + ").next", "expected " + wanted);
            }
        }
    }

    private static JsonValue readObject(String source, String json) {
        try {
            var root = new JsonReader().parse(json);
            if (root == null || !root.isObject()) throw invalid(source, "expected a JSON object");
            return root;
        } catch (SerializationException badJson) {
            throw invalid(source, "invalid JSON: " + badJson.getMessage());
        }
    }

    private static ContentId claimedId(JsonValue row, String field, String kind, String where, Set<ContentId> claims) {
        var key = id(row.get(field), kind, where + "." + field);
        if (!claims.add(key)) throw invalid(where + "." + field, "duplicate ID " + key);
        return key;
    }

    private static ContentId id(JsonValue value, String kind, String field) {
        if (value == null || !value.isString()) throw invalid(field, "expected a namespaced " + kind + " ID");
        var raw = value.asString();
        ContentId id;
        try {
            id = new ContentId(raw);
        } catch (IllegalArgumentException badId) {
            throw invalid(field, badId.getMessage());
        }
        int start = raw.indexOf(':') + 1;
        if (!raw.startsWith(kind + "/", start)) {
            throw invalid(field, "expected a " + kind + "/ ID, got " + id);
        }
        return id;
    }

    private static String readName(JsonValue row, String where, Set<String> names) {
        var name = row.get("name");
        if (name == null || !name.isString() || name.asString().isBlank()) {
            throw invalid(where + ".name", "expected a nonempty region name");
        }
        String text = name.asString().strip();
        if (!names.add(text.toLowerCase(Locale.ROOT))) throw invalid(where + ".name", "duplicate region name " + text);
        return text;
    }

    private static IllegalArgumentException invalid(String field, String reason) {
        return new IllegalArgumentException(field + ": " + reason);
    }
}

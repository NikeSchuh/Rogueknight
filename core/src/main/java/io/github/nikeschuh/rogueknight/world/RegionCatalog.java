package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import io.github.nikeschuh.rogueknight.content.CampaignManifestValidator;
import io.github.nikeschuh.rogueknight.content.CampaignRoute;
import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Playable region descriptions. Reserved campaign stops are not runtime asset claims. */
public final class RegionCatalog {
    public static final String RESOURCE = "content/regions.json";
    private static final String MANIFEST = "content/campaign.json";

    public record MapSpec(ContentId id, String asset, List<ContentId> spawns) {
        public MapSpec { spawns = List.copyOf(spawns); }
    }

    /** Ambience is a streaming music asset when present, not a short sound effect. */
    public record Region(ContentId id, List<MapSpec> maps, ContentId palette,
                         Optional<String> ambience, int difficultyTier) {
        public Region { maps = List.copyOf(maps); }
    }

    private final Map<ContentId, Region> regions;
    private final Map<ContentId, Region> byMap;

    private RegionCatalog(Map<ContentId, Region> regions) {
        this.regions = Map.copyOf(regions);
        var index = new LinkedHashMap<ContentId, Region>();
        for (var region : regions.values()) for (var map : region.maps()) index.put(map.id(), region);
        byMap = Map.copyOf(index);
    }

    public Optional<Region> find(ContentId id) { return Optional.ofNullable(regions.get(id)); }
    public Optional<Region> forMap(ContentId id) { return Optional.ofNullable(byMap.get(id)); }
    public Region require(ContentId id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Region has no playable asset profile: " + id));
    }

    public static RegionCatalog loadBundled(ContentCatalog content) {
        var route = CampaignRoute.loadDefault();
        var manifest = readBundled(MANIFEST);
        route.verifyPlayablePredecessor(MANIFEST, manifest);
        var result = read(RESOURCE, readBundled(RESOURCE), MANIFEST, manifest, route,
            id -> {
                try { LightingPresets.authored().require(id); return true; }
                catch (IllegalArgumentException unknown) { return false; }
            }, id -> content.encounter(id).isPresent(),
            path -> RegionCatalog.class.getResource("/" + path) != null);
        var threat = ThreatTiers.authored();
        for (var profile : result.regions.values()) {
            int expected = threat.forRegion(profile.id()).level();
            if (profile.difficultyTier() != expected) {
                throw invalid(RESOURCE + " (" + profile.id() + ").difficultyTier",
                    "expected campaign threat tier " + expected);
            }
        }
        return result;
    }

    static RegionCatalog read(String source, String json, String manifestSource, String manifest,
                              CampaignRoute route, Predicate<ContentId> paletteExists,
                              Predicate<ContentId> encounterExists, Predicate<String> assetExists) {
        var manifestErrors = CampaignManifestValidator.validate(manifestSource, manifest,
            CampaignManifestValidator.Mode.RELEASE);
        if (!manifestErrors.isEmpty()) throw new IllegalArgumentException(String.join("\n", manifestErrors));
        var declared = new LinkedHashMap<ContentId, Set<ContentId>>();
        for (var region : object(manifestSource, manifest).get("regions")) {
            String where = manifestSource + " region " + region.getString("id");
            var id = id(region.get("id"), "region", where);
            declared.put(id, keys(region.get("rooms"), "room", where + ".rooms"));
        }

        var root = object(source, json);
        if (number(root.get("version"), source + ".version") != 1) {
            throw invalid(source + ".version", "expected region schema version 1");
        }
        var rows = array(root.get("regions"), source + ".regions");
        var result = new LinkedHashMap<ContentId, Region>();
        for (var record : rows) {
            String where = source + " regions[" + result.size() + "]";
            if (!record.isObject()) throw invalid(where, "expected a region object");
            var key = id(record.get("id"), "region", where + ".id");
            where += " (" + key + ")";
            if (!key.equals(route.startsAfter()) && route.region(key).isEmpty()) {
                throw invalid(where, "region is not on the campaign route");
            }
            var expected = declared.get(key);
            if (expected == null || expected.isEmpty()) {
                throw invalid(where, "campaign reservation does not declare any playable maps");
            }
            var palette = id(record.get("palette"), "lighting", where + ".palette");
            if (!paletteExists.test(palette)) throw invalid(where + ".palette", "unknown palette " + palette);
            var ambient = record.get("ambience");
            if (ambient == null) throw invalid(where + ".ambience", "expected an explicit streaming asset path or null");
            var ambience = ambient.isNull() ? Optional.<String>empty()
                : Optional.of(asset(ambient, "audio/", "\\.(ogg|wav|mp3)", where + ".ambience", assetExists));
            int tier = number(record.get("difficultyTier"), where + ".difficultyTier");
            if (tier < 1 || tier > ThreatTiers.COUNT) throw invalid(where + ".difficultyTier", "expected a tier from 1 to " + ThreatTiers.COUNT);

            var maps = new ArrayList<MapSpec>();
            var actual = new LinkedHashSet<ContentId>();
            for (var map : array(record.get("maps"), where + ".maps")) {
                String at = where + ".maps[" + maps.size() + "]";
                if (!map.isObject()) throw invalid(at, "expected a map object");
                var mapId = id(map.get("id"), "room", at + ".id");
                if (!expected.contains(mapId)) throw invalid(at, "map " + mapId + " does not belong to " + key);
                if (!actual.add(mapId)) throw invalid(at, "duplicate map " + mapId);
                var path = asset(map.get("asset"), "maps/", "\\.tmx", at + ".asset", assetExists);
                var spawns = keys(map.get("spawns"), "encounter", at + ".spawns");
                for (var spawn : spawns) if (!encounterExists.test(spawn)) {
                    throw invalid(at + ".spawns", "unknown encounter " + spawn);
                }
                maps.add(new MapSpec(mapId, path, List.copyOf(spawns)));
            }
            if (!actual.equals(expected)) throw invalid(where + ".maps", "must describe exactly the playable manifest maps");
            if (result.putIfAbsent(key, new Region(key, maps, palette, ambience, tier)) != null) {
                throw invalid(where, "duplicate region profile");
            }
        }
        if (!result.keySet().equals(declared.keySet())) {
            throw invalid(source, "every concrete manifest region requires one playable asset profile");
        }
        return new RegionCatalog(result);
    }

    private static JsonValue object(String source, String json) {
        try {
            var root = new JsonReader().parse(json);
            if (root == null || !root.isObject()) throw new IllegalArgumentException("expected an object");
            return root;
        } catch (RuntimeException error) {
            throw invalid(source, error.getMessage());
        }
    }

    private static JsonValue array(JsonValue value, String where) {
        if (value == null || !value.isArray()) throw invalid(where, "expected an array");
        return value;
    }

    private static int number(JsonValue value, String where) {
        if (value == null || !value.isLong() || value.asLong() < Integer.MIN_VALUE
            || value.asLong() > Integer.MAX_VALUE) throw invalid(where, "expected an integer");
        return value.asInt();
    }

    private static Set<ContentId> keys(JsonValue value, String kind, String where) {
        var result = new LinkedHashSet<ContentId>();
        for (var row : array(value, where)) {
            var key = id(row, kind, where);
            if (!result.add(key)) throw invalid(where, "duplicate " + key);
        }
        return result;
    }

    private static ContentId id(JsonValue value, String kind, String where) {
        if (value == null || !value.isString()) throw invalid(where, "expected a namespaced " + kind + " ID");
        var text = value.asString();
        ContentId result;
        try { result = new ContentId(text); }
        catch (IllegalArgumentException error) { throw invalid(where, error.getMessage()); }
        if (!text.substring(text.indexOf(':') + 1).startsWith(kind + "/")) {
            throw invalid(where, "expected a " + kind + "/ ID");
        }
        return result;
    }

    private static String asset(JsonValue value, String prefix, String extension, String where,
                                Predicate<String> exists) {
        if (value == null || !value.isString()) throw invalid(where, "expected an asset path");
        var name = value.asString();
        if (!name.matches(prefix + "(?:[a-z0-9_-]+/)*[a-z0-9_-]+" + extension) || !exists.test(name)) {
            throw invalid(where, "invalid or missing asset " + name);
        }
        return name;
    }

    private static String readBundled(String path) {
        try (var stream = RegionCatalog.class.getResourceAsStream("/" + path)) {
            if (stream == null) throw invalid(path, "missing bundled data");
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Could not read " + path, error);
        }
    }

    private static IllegalArgumentException invalid(String where, String reason) {
        return new IllegalArgumentException(where + ": " + reason);
    }
}

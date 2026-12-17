package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import io.github.nikeschuh.rogueknight.content.CampaignRoute;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Provisional campaign scalars. Room caps, safe arrivals, and authored encounters remain authoritative. */
public final class ThreatTiers {
    public static final String RESOURCE = "content/threat-tiers.json";
    public static final int COUNT = 10;
    public static final int STANDARD_ENEMY_COST = 100;

    public record Tier(int level, ContentId region, int healthPercent, int damagePercent, int encounterBudget) {
        public Tier {
            Objects.requireNonNull(region, "tier region");
            if (level < 1 || level > COUNT || healthPercent < 100 || healthPercent > 300
                || damagePercent < 100 || damagePercent > 250
                || encounterBudget < STANDARD_ENEMY_COST || encounterBudget > 2_000) {
                throw new IllegalArgumentException("Invalid threat tier " + level + " for " + region);
            }
        }

        public int scaleHealth(int baseHealth) {
            if (baseHealth < 1) throw new IllegalArgumentException("Enemy health must be positive");
            return (int) Math.min(Integer.MAX_VALUE, ((long) baseHealth * healthPercent + 50L) / 100L);
        }

        /** Retain fractional damage until the normal armor/resistance calculation rounds the hit. */
        public double scaleDamage(double baseDamage) {
            if (!Double.isFinite(baseDamage) || baseDamage < 0) {
                throw new IllegalArgumentException("Enemy damage must be finite and nonnegative");
            }
            return Math.min(Double.MAX_VALUE, baseDamage * (damagePercent / 100.0));
        }

        /** Each ordinary enemy costs 100 points; a larger budget never exceeds the room cap. */
        public int encounterLimit(int roomCap) {
            if (roomCap < 0) throw new IllegalArgumentException("Room cap must be nonnegative");
            return Math.min(roomCap, encounterBudget / STANDARD_ENEMY_COST);
        }
    }

    private static final Set<String> ROOT_FIELDS = Set.of("version", "tiers");
    private static final Set<String> TIER_FIELDS = Set.of("level", "region", "healthPercent", "damagePercent", "encounterBudget");
    private final ContentId introductoryRegion;
    private final List<Tier> tiers;

    private ThreatTiers(ContentId introductoryRegion, List<Tier> tiers) {
        this.introductoryRegion = introductoryRegion;
        this.tiers = List.copyOf(tiers);
    }

    public List<Tier> tiers() { return tiers; }

    public Tier require(int level) {
        if (level < 1 || level > COUNT) throw new IllegalArgumentException("Unknown threat tier " + level);
        return tiers.get(level - 1);
    }

    /** The playable introduction uses neutral tier one, outside the ten campaign stops. */
    public Tier forRegion(ContentId id) {
        if (introductoryRegion.equals(id)) return require(1);
        return tiers.stream().filter(tier -> tier.region().equals(id)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("No threat tier for " + id));
    }

    public static ThreatTiers authored() { return Authored.DATA; }

    private static final class Authored {
        private static final ThreatTiers DATA = loadBundled();

        private static ThreatTiers loadBundled() {
            try (var input = ThreatTiers.class.getResourceAsStream("/" + RESOURCE)) {
                if (input == null) throw invalid(RESOURCE, "resource is missing");
                return read(RESOURCE, new String(input.readAllBytes(), StandardCharsets.UTF_8), CampaignRoute.loadDefault());
            } catch (IOException error) {
                throw new IllegalStateException("Could not read " + RESOURCE, error);
            }
        }
    }

    public static ThreatTiers read(String source, String json, CampaignRoute route) {
        final JsonValue root;
        try {
            root = new JsonReader().parse(json);
        } catch (SerializationException badJson) {
            throw invalid(source, "invalid JSON: " + badJson.getMessage());
        }
        checkObject(root, ROOT_FIELDS, source);
        integer(root, "version", 1, 1, source);
        var rows = root.get("tiers");
        if (rows == null || !rows.isArray() || rows.size != COUNT || route.regions().size() != COUNT) {
            throw invalid(source + ".tiers", "expected exactly " + COUNT + " tiers in campaign order");
        }

        var tiers = new ArrayList<Tier>(COUNT);
        for (var row : rows) {
            int index = tiers.size();
            int number = index + 1;
            var region = route.regions().get(index).id();
            var where = source + " tier " + number + " (" + region + ")";
            checkObject(row, TIER_FIELDS, where);
            integer(row, "level", number, number, where);
            var id = row.get("region");
            if (id == null || !id.isString() || !region.value().equals(id.asString())) {
                throw invalid(where + ".region", "expected " + region + " in campaign order");
            }
            int health = integer(row, "healthPercent", 100, 300, where);
            int damage = integer(row, "damagePercent", 100, 250, where);
            int budget = integer(row, "encounterBudget", STANDARD_ENEMY_COST, 2_000, where);
            if (index == 0) {
                if (health != 100 || damage != 100 || budget < 400) {
                    throw invalid(where, "the introductory baseline requires 100% health, 100% damage, and a budget of at least 400");
                }
            } else {
                var previous = tiers.get(index - 1);
                if (health <= previous.healthPercent()) throw invalid(where + ".healthPercent", "must increase");
                if (damage <= previous.damagePercent()) throw invalid(where + ".damagePercent", "must increase");
                if (budget <= previous.encounterBudget()) throw invalid(where + ".encounterBudget", "must increase");
            }
            tiers.add(new Tier(number, region, health, damage, budget));
        }
        return new ThreatTiers(route.startsAfter(), tiers);
    }

    private static void checkObject(JsonValue object, Set<String> allowed, String where) {
        if (object == null || !object.isObject()) throw invalid(where, "expected an object");
        var seen = new java.util.HashSet<String>();
        for (var child : object) {
            if (!allowed.contains(child.name())) throw invalid(where + "." + child.name(), "unexpected field");
            if (!seen.add(child.name())) throw invalid(where + "." + child.name(), "duplicate field");
        }
    }

    private static int integer(JsonValue object, String field, int min, int max, String where) {
        var value = object.get(field);
        if (value == null || !value.isLong() || value.asLong() < min || value.asLong() > max) {
            throw invalid(where + "." + field, min == max ? "expected " + min : "expected an integer from " + min + " to " + max);
        }
        return value.asInt();
    }

    private static IllegalArgumentException invalid(String field, String reason) {
        return new IllegalArgumentException(field + ": " + reason);
    }
}

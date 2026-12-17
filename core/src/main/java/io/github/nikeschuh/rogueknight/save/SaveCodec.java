package io.github.nikeschuh.rogueknight.save;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.SerializationException;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Player;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Tile;

import io.github.nikeschuh.rogueknight.knowledge.JournalNotes;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.equipment.inventory.InventoryCodec;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Versioned JSON boundary. No filesystem, game objects, GL, or platform services. */
public final class SaveCodec {
    public static final class UnsupportedVersion extends IllegalArgumentException {
        private final int version;
        public UnsupportedVersion(int version) {
            super("version: unsupported save version " + version);
            this.version = version;
        }
        public int version() { return version; }
    }

    public record Decoded(SaveSnapshot snapshot, int originalVersion) {}

    private SaveCodec() {}

    public static String encode(SaveSnapshot snapshot) {
        var buffer = new StringWriter();
        try (var json = new JsonWriter(buffer)) {
            json.setOutputType(JsonWriter.OutputType.json);
            var shrine = snapshot.shrine();
            var actor = snapshot.player();
            var stats = actor.baseAttributes();
            json.object().set("version", snapshot.version()).set("seed", Long.toString(snapshot.seed()));
            json.object("shrine").set("room", shrine.roomId().value()).set("id", shrine.shrineId().value()).pop();
            json.object("player").set("room", actor.roomId().value()).set("x", actor.x()).set("y", actor.y())
                .set("facing", actor.facing().name().toLowerCase(Locale.ROOT))
                .set("health", actor.health()).set("focus", actor.focus()).set("stamina", actor.stamina())
                .set("flaskCharges", actor.flaskCharges());
            json.object("baseAttributes").set("vitality", stats.vitality()).set("agility", stats.agility())
                .set("faith", stats.faith()).set("tech", stats.tech()).pop().pop();
            json.object("equipment");
            for (var entry : ordered(snapshot.equipment())) json.set(entry.getKey().value(), entry.getValue().value());
            json.pop().object("worldFlags");
            for (var entry : ordered(snapshot.worldFlags())) json.set(entry.getKey().value(), entry.getValue());
            json.pop().array("discoveredFacts");
            for (var fact : snapshot.discoveredFacts().stream().map(ContentId::value).sorted().toList()) json.value(fact);
            json.pop().object("exploration");
            int remainingExploredTiles = ExplorationTileRuns.MAX_TILES_PER_SAVE;
            for (var entry : ordered(snapshot.exploration())) {
                String room = entry.getKey().value();
                remainingExploredTiles -= entry.getValue().size();
                if (remainingExploredTiles < 0) throw bad("exploration", "too many explored tiles");
                json.array(room);
                ExplorationTileRuns.write(json, entry.getValue(), "exploration." + room);
                json.pop();
            }
            json.pop();
            if (!JournalNotes.EMPTY.equals(snapshot.journal())) writeJournal(json, snapshot.journal());
            if (!AbilityLoadout.DEFAULT.equals(snapshot.loadout())) {
                json.array("abilityLoadout");
                for (var slot : snapshot.loadout().slots()) json.value(slot.id());
                json.pop();
            }
            if (!Inventory.Snapshot.EMPTY.equals(snapshot.inventory())) InventoryCodec.write(json, snapshot.inventory());
            if (snapshot.playTicks() >= 0) json.set("playTicks", Long.toString(snapshot.playTicks()));
            if (snapshot.savedAt() != null) json.set("savedAt", snapshot.savedAt().toString());
            json.pop();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        return buffer + "\n";
    }

    private static void writeJournal(JsonWriter json, JournalNotes notes) throws IOException {
        json.object("journal").object("sources");
        for (var entry : ordered(notes.sources())) {
            json.object(entry.getKey().value());
            for (var source : ordered(entry.getValue())) json.set(source.getKey().value(), source.getValue().value());
            json.pop();
        }
        json.pop().object("enemies");
        for (var entry : ordered(notes.enemies())) json.set(entry.getKey().value(), entry.getValue().value());
        json.pop().array("read");
        for (var id : notes.read().stream().map(ContentId::value).sorted().toList()) json.value(id);
        json.pop().pop();
    }

    private static JournalNotes readJournal(JsonValue node) {
        if (node == null) return JournalNotes.EMPTY;
        fields(node, "journal", "sources", "enemies", "read");
        var sources = readMap(node.get("sources"), "journal.sources", entry ->
            readMap(entry, "journal.sources." + entry.name(), room -> id(room, "journal.sources.room")));
        var enemies = readMap(node.get("enemies"), "journal.enemies", room -> id(room, "journal.enemies.room"));
        var read = new HashSet<ContentId>();
        if (!node.get("read").isArray()) throw bad("journal.read", "expected an array");
        for (var value : node.get("read")) {
            if (!read.add(id(value, "journal.read"))) throw bad("journal.read", "duplicate ID");
        }
        return new JournalNotes(sources, enemies, read);
    }

    private static <T> List<Map.Entry<ContentId, T>> ordered(Map<ContentId, T> map) {
        return map.entrySet().stream().sorted(Comparator.comparing(entry -> entry.getKey().value())).toList();
    }

    public static SaveSnapshot decode(String text) { return decodeWithVersion(text).snapshot(); }

    public static Decoded decodeWithVersion(String text) {
        final JsonValue parsed;
        try {
            parsed = new JsonReader().parse(text);
        } catch (SerializationException error) {
            throw new IllegalArgumentException("Save is not valid JSON", error);
        }
        int originalVersion = versionOf(parsed);
        var root = SaveMigrations.current(parsed, originalVersion);
        fieldsWithOptional(root, "save", Set.of("playTicks", "savedAt", "journal", "abilityLoadout", "inventory"),
            "version", "seed", "shrine", "player", "equipment", "worldFlags", "discoveredFacts", "exploration");
        long seed;
        try { seed = Long.parseLong(string(root.get("seed"), "seed")); }
        catch (NumberFormatException error) { throw bad("seed", "expected a signed 64-bit decimal string"); }

        var shrine = root.get("shrine");
        fields(shrine, "shrine", "room", "id");
        var checkpoint = new Shrine(id(shrine.get("room"), "shrine.room"), id(shrine.get("id"), "shrine.id"));

        var actor = root.get("player");
        fields(actor, "player", "room", "x", "y", "facing", "health", "focus", "stamina", "flaskCharges", "baseAttributes");
        var stats = actor.get("baseAttributes");
        fields(stats, "player.baseAttributes", "vitality", "agility", "faith", "tech");
        var base = new Values(integer(stats.get("vitality"), "player.baseAttributes.vitality"),
            integer(stats.get("agility"), "player.baseAttributes.agility"), integer(stats.get("faith"), "player.baseAttributes.faith"),
            integer(stats.get("tech"), "player.baseAttributes.tech"));
        var facing = facing(actor.get("facing"));
        var player = new Player(id(actor.get("room"), "player.room"), position(actor.get("x"), "player.x"),
            position(actor.get("y"), "player.y"), facing, base, integer(actor.get("health"), "player.health"),
            integer(actor.get("focus"), "player.focus"), integer(actor.get("stamina"), "player.stamina"),
            integer(actor.get("flaskCharges"), "player.flaskCharges"));

        var equipment = readMap(root.get("equipment"), "equipment", value -> id(value, "equipment." + value.name()));
        var flags = readMap(root.get("worldFlags"), "worldFlags", value -> {
            if (!value.isBoolean()) throw bad("worldFlags." + value.name(), "expected boolean");
            return value.asBoolean();
        });
        var facts = new HashSet<ContentId>();
        var discoveries = root.get("discoveredFacts");
        if (!discoveries.isArray()) throw bad("discoveredFacts", "expected an array");
        for (var value : discoveries) {
            var fact = id(value, "discoveredFacts");
            if (!facts.add(fact)) throw bad("discoveredFacts", "duplicate ID " + fact);
        }
        var exploration = readExploration(root.get("exploration"));
        long playTicks = -1;
        if (root.has("playTicks")) {
            try { playTicks = Long.parseLong(string(root.get("playTicks"), "playTicks")); }
            catch (NumberFormatException error) { throw bad("playTicks", "expected a nonnegative decimal string"); }
            if (playTicks < 0) throw bad("playTicks", "expected a nonnegative decimal string");
        }
        Instant savedAt = null;
        if (root.has("savedAt")) {
            try { savedAt = Instant.parse(string(root.get("savedAt"), "savedAt")); }
            catch (DateTimeParseException error) { throw bad("savedAt", "expected an ISO-8601 timestamp"); }
        }
        return new Decoded(new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, seed, checkpoint, player,
            equipment, flags, facts, exploration, playTicks, savedAt, readJournal(root.get("journal")), readLoadout(root.get("abilityLoadout")),
            InventoryCodec.read(root.get("inventory"))), originalVersion);
    }

    private static AbilityLoadout readLoadout(JsonValue node) {
        if (node == null) return AbilityLoadout.DEFAULT;
        if (!node.isArray() || node.size != AbilityLoadout.SIZE) throw bad("abilityLoadout", "expected three assignments");
        var result = new java.util.ArrayList<Ability>(AbilityLoadout.SIZE);
        for (var entry : node) {
            String path = "abilityLoadout[" + result.size() + "]";
            String value = string(entry, path);
            try { result.add(Ability.byId(value)); }
            catch (IllegalArgumentException error) { throw bad(path, error.getMessage()); }
        }
        return new AbilityLoadout(result);
    }

    private static Map<ContentId, Set<Tile>> readExploration(JsonValue object) {
        // A shared budget caps expanded data even if a save contains many individual rooms.
        var budget = new int[] { ExplorationTileRuns.MAX_TILES_PER_SAVE };
        return readMap(object, "exploration", value -> {
            var tiles = ExplorationTileRuns.read(value, "exploration." + value.name(), budget[0]);
            budget[0] -= tiles.size();
            return tiles;
        });
    }

    private static <T> Map<ContentId, T> readMap(JsonValue object, String path, Function<JsonValue, T> parser) {
        if (!object.isObject()) throw bad(path, "expected an object");
        var result = new LinkedHashMap<ContentId, T>();
        for (var field : object) {
            ContentId key;
            try { key = new ContentId(field.name()); }
            catch (IllegalArgumentException error) { throw bad(path, error.getMessage()); }
            if (result.containsKey(key)) throw bad(path, "duplicate ID " + key);
            result.put(key, parser.apply(field));
        }
        return result;
    }

    static void fields(JsonValue object, String path, String... names) {
        fieldsWithOptional(object, path, Set.of(), names);
    }

    private static void fieldsWithOptional(JsonValue object, String path, Set<String> optional, String... names) {
        if (object == null || !object.isObject()) throw bad(path, "expected an object");
        var unseen = new HashSet<>(List.of(names));
        var unseenOptional = new HashSet<>(optional);
        for (var field : object) {
            if (!unseen.remove(field.name()) && !unseenOptional.remove(field.name())) {
                throw bad(path, "unexpected or repeated field '" + field.name() + "'");
            }
        }
        if (!unseen.isEmpty()) throw bad(path, "missing " + unseen.stream().sorted().toList());
    }

    private static ActorFacing facing(JsonValue node) {
        var label = string(node, "player.facing");
        try { return ActorFacing.valueOf(label.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException error) { throw bad("player.facing", "expected south, west, north, or east"); }
    }

    private static ContentId id(JsonValue value, String path) {
        var text = string(value, path);
        try { return new ContentId(text); }
        catch (IllegalArgumentException error) { throw bad(path, error.getMessage()); }
    }

    private static String string(JsonValue value, String path) {
        if (value == null || !value.isString()) throw bad(path, "expected a string");
        return value.asString();
    }

    static int versionOf(JsonValue root) {
        if (root == null || !root.isObject()) throw bad("save", "expected an object");
        JsonValue version = null;
        for (var field : root) {
            if (!"version".equals(field.name())) continue;
            if (version != null) throw bad("version", "duplicate field");
            version = field;
        }
        return integer(version, "version");
    }

    private static int integer(JsonValue value, String path) {
        if (value == null || !value.isLong() || value.asLong() < 0 || value.asLong() > Integer.MAX_VALUE) {
            throw bad(path, "expected a nonnegative integer");
        }
        return value.asInt();
    }

    private static double position(JsonValue value, String path) {
        if (value == null || !value.isNumber() || !Double.isFinite(value.asDouble()) || value.asDouble() < 0) {
            throw bad(path, "expected a finite nonnegative number");
        }
        return value.asDouble();
    }

    static IllegalArgumentException bad(String path, String message) {
        return new IllegalArgumentException(path + ": " + message);
    }
}

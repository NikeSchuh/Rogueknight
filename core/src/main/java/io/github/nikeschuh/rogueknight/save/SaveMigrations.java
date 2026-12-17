package io.github.nikeschuh.rogueknight.save;

import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonValue.ValueType;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Map;
import java.util.function.UnaryOperator;

/** Explicit one-version migrations. Work on an in-memory parse tree, never the source file. */
final class SaveMigrations {
    private static final SaveMigrations BUILT_IN = new SaveMigrations(Map.of(0, SaveMigrations::fromPrototype, 1, SaveMigrations::fromTiles,
        2, SaveMigrations::fromBeforeInventory, 3, SaveMigrations::fromBeforeEquipment, 4, SaveMigrations::fromBeforeItemBonuses));
    private final Map<Integer, UnaryOperator<JsonValue>> steps;

    SaveMigrations(Map<Integer, UnaryOperator<JsonValue>> steps) {
        this.steps = Map.copyOf(steps);
    }

    static JsonValue current(JsonValue root, int version) { return BUILT_IN.upgrade(root, version); }

    JsonValue upgrade(JsonValue root, int version) {
        if (version > SaveSnapshot.CURRENT_VERSION) throw new SaveCodec.UnsupportedVersion(version);
        while (version < SaveSnapshot.CURRENT_VERSION) {
            var step = steps.get(version);
            if (step == null) throw new SaveCodec.UnsupportedVersion(version);
            root = step.apply(root);
            int next = SaveCodec.versionOf(root);
            if (next != version + 1) {
                throw new IllegalStateException("Migration " + version + " must produce version " + (version + 1));
            }
            version = next;
        }
        return root;
    }

    /** v5 item bonuses are optional; v4 resolved instances already migrate without rerolls. */
    private static JsonValue fromBeforeItemBonuses(JsonValue root) {
        root.get("version").set(5L, null);
        return root;
    }

    /** v4 keeps legacy template IDs and optionally records equipment as resolved instances. */
    private static JsonValue fromBeforeEquipment(JsonValue root) {
        root.get("version").set(4L, null);
        return root;
    }

    /** v3 adds an optional bag and ground contents. Missing inventory means an empty inventory. */
    private static JsonValue fromBeforeInventory(JsonValue root) {
        root.get("version").set(3L, null);
        return root;
    }

    /** v2 still accepts every v1 tile pair; the v2 writer may coalesce them into runs. */
    private static JsonValue fromTiles(JsonValue root) {
        root.get("version").set(2L, null);
        return root;
    }

    /** v0 prototype used a numeric seed and visited room IDs without per-tile exploration. */
    private static JsonValue fromPrototype(JsonValue root) {
        SaveCodec.fields(root, "save v0", "version", "seed", "shrine", "player", "equipment",
            "worldFlags", "discoveredFacts", "visitedRooms");
        var seed = root.get("seed");
        if (!seed.isLong()) throw SaveCodec.bad("seed", "v0 requires an integer");
        seed.set(Long.toString(seed.asLong()));

        var rooms = root.get("visitedRooms");
        if (!rooms.isArray()) throw SaveCodec.bad("visitedRooms", "expected an array");
        var exploration = new JsonValue(ValueType.object);
        for (var room : rooms) {
            if (!room.isString()) throw SaveCodec.bad("visitedRooms", "expected room IDs");
            var id = new ContentId(room.asString()).value();
            if (exploration.has(id)) throw SaveCodec.bad("visitedRooms", "duplicate ID " + id);
            exploration.addChild(id, new JsonValue(ValueType.array));
        }
        root.remove("visitedRooms");
        root.addChild("exploration", exploration);

        var player = root.get("player");
        SaveCodec.fields(player, "player v0", "room", "x", "y", "facing", "health", "focus", "stamina");
        var stats = new JsonValue(ValueType.object);
        var base = CombatAttributes.ROWAN_BASE;
        stats.addChild("vitality", new JsonValue(base.vitality()));
        stats.addChild("agility", new JsonValue(base.agility()));
        stats.addChild("faith", new JsonValue(base.faith()));
        stats.addChild("tech", new JsonValue(base.tech()));
        player.addChild("baseAttributes", stats);
        player.addChild("flaskCharges", new JsonValue(3));
        root.get("version").set(1L, null);
        return root;
    }
}

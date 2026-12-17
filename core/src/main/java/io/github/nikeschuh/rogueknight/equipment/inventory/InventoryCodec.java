package io.github.nikeschuh.rogueknight.equipment.inventory;

import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemCodec;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentSlot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;

/** Save boundary for item ownership and placement; delegates item fields to ItemCodec without rerolling. */
public final class InventoryCodec {
    private InventoryCodec() {}

    public static void write(JsonWriter json, Inventory.Snapshot inventory) throws IOException {
        json.object("inventory").array("slots");
        for (var entry : inventory.slots().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).toList()) {
            json.object().set("slot", entry.getKey().intValue()).json("item", ItemCodec.encode(entry.getValue()).strip()).pop();
        }
        json.pop().array("ground");
        for (var drop : inventory.ground()) {
            var pos = drop.placement();
            json.object().set("room", pos.room().value()).set("x", pos.x()).set("y", pos.y())
                .json("item", ItemCodec.encode(drop.item()).strip()).pop();
        }
        json.pop();
        if (!inventory.equipped().isEmpty()) {
            json.array("equipped");
            for (var slot : EquipmentSlot.values()) {
                var item = inventory.equipped().get(slot);
                if (item != null) {
                    json.object().set("slot", slot.id().value()).json("item", ItemCodec.encode(item).strip()).pop();
                }
            }
            json.pop();
        }
        json.pop();
    }

    public static Inventory.Snapshot read(JsonValue root) {
        if (root == null) return Inventory.Snapshot.EMPTY;
        try {
            if (root.has("equipped")) fields(root, "slots", "ground", "equipped");
            else fields(root, "slots", "ground");
            var slots = new LinkedHashMap<Integer, ItemInstance>();
            var drops = new ArrayList<Inventory.GroundItem>();
            var bag = root.require("slots");
            var world = root.require("ground");
            if (!bag.isArray() || bag.size > Inventory.CAPACITY || !world.isArray()
                || world.size > Inventory.MAX_GROUND_ITEMS) {
                throw new IllegalArgumentException("Invalid number of bag slots or ground items");
            }
            for (var entry : bag) {
                fields(entry, "slot", "item");
                var index = entry.get("slot");
                if (!index.isLong() || index.asLong() < 0 || index.asLong() >= Inventory.CAPACITY
                    || slots.putIfAbsent(index.asInt(), item(entry)) != null) {
                    throw new IllegalArgumentException("Invalid or repeated bag slot");
                }
            }
            for (var entry : world) {
                fields(entry, "room", "x", "y", "item");
                var room = entry.get("room");
                var x = entry.get("x");
                var y = entry.get("y");
                if (!room.isString() || !x.isNumber() || !y.isNumber()) {
                    throw new IllegalArgumentException("Invalid ground item location");
                }
                drops.add(new Inventory.GroundItem(item(entry),
                    new Inventory.Placement(new ContentId(room.asString()), x.asDouble(), y.asDouble())));
            }
            var equipped = new EnumMap<EquipmentSlot, ItemInstance>(EquipmentSlot.class);
            var equipment = root.get("equipped");
            if (equipment != null) {
                if (!equipment.isArray() || equipment.size > EquipmentSlot.values().length) {
                    throw new IllegalArgumentException("Invalid number of equipped items");
                }
                for (var entry : equipment) {
                    fields(entry, "slot", "item");
                    var key = entry.get("slot");
                    if (!key.isString()) throw new IllegalArgumentException("Invalid equipment slot ID");
                    var slot = EquipmentSlot.fromId(new ContentId(key.asString()));
                    if (equipped.putIfAbsent(slot, item(entry)) != null) {
                        throw new IllegalArgumentException("Repeated equipment slot " + slot.id());
                    }
                }
            }
            return new Inventory.Snapshot(slots, drops, equipped);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("inventory: " + error.getMessage(), error);
        }
    }

    private static ItemInstance item(JsonValue node) {
        return ItemCodec.decode(node.get("item").toJson(JsonWriter.OutputType.json));
    }

    private static void fields(JsonValue node, String... names) {
        if (!node.isObject()) throw new IllegalArgumentException("Expected an object");
        var remaining = new HashSet<>(Set.of(names));
        for (var field : node) {
            if (!remaining.remove(field.name())) throw new IllegalArgumentException("Unexpected inventory field " + field.name());
        }
        if (!remaining.isEmpty()) throw new IllegalArgumentException("Missing inventory fields " + remaining);
    }
}

package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;

import io.github.nikeschuh.rogueknight.knowledge.JournalNotes;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Versioned, immutable persistent run data; unfinished combat is not serialized. */
public record SaveSnapshot(int version, long seed, Shrine shrine, Player player,
                           Map<ContentId, ContentId> equipment, Map<ContentId, Boolean> worldFlags,
                           Set<ContentId> discoveredFacts, Map<ContentId, Set<Tile>> exploration, long playTicks, Instant savedAt,
                           JournalNotes journal, AbilityLoadout loadout, Inventory.Snapshot inventory) {
    public static final int CURRENT_VERSION = 5;

    public record Shrine(ContentId roomId, ContentId shrineId) {
        public Shrine {
            Objects.requireNonNull(roomId, "shrine room ID");
            Objects.requireNonNull(shrineId, "shrine ID");
        }
    }

    /** Player feet in room-local world pixels, not camera coordinates. */
    public record Player(ContentId roomId, double x, double y, ActorFacing facing, Values baseAttributes,
                         int health, int focus, int stamina, int flaskCharges) {
        public Player {
            Objects.requireNonNull(roomId, "player room ID");
            Objects.requireNonNull(facing, "facing");
            Objects.requireNonNull(baseAttributes, "base attributes");
            if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || y < 0) {
                throw new IllegalArgumentException("Invalid room-local player position");
            }
            if (health < 0 || focus < 0 || stamina < 0 || flaskCharges < 0) {
                throw new IllegalArgumentException("Player resources and flask charges must be nonnegative");
            }
        }
    }

    /** Integer room-local tile coordinate. An empty set can still mark a room visited. */
    public record Tile(int x, int y) {
        public Tile {
            if (x < 0 || y < 0) throw new IllegalArgumentException("Explored tile coordinates must be nonnegative");
        }
    }

    /** Old v1 snapshots may not have playtime or a recorded save timestamp. */
    public SaveSnapshot(int version, long seed, Shrine shrine, Player player,
                        Map<ContentId, ContentId> equipment, Map<ContentId, Boolean> worldFlags,
                        Set<ContentId> discoveredFacts, Map<ContentId, Set<Tile>> exploration) {
        this(version, seed, shrine, player, equipment, worldFlags, discoveredFacts, exploration, -1, null);
    }

    public SaveSnapshot(int version, long seed, Shrine shrine, Player player,
                        Map<ContentId, ContentId> equipment, Map<ContentId, Boolean> worldFlags,
                        Set<ContentId> discoveredFacts, Map<ContentId, Set<Tile>> exploration, long playTicks, Instant savedAt) {
        this(version, seed, shrine, player, equipment, worldFlags, discoveredFacts, exploration, playTicks, savedAt,
            JournalNotes.EMPTY);
    }

    /** Legacy snapshots and fixtures use the starter assignments. */
    public SaveSnapshot(int version, long seed, Shrine shrine, Player player,
                        Map<ContentId, ContentId> equipment, Map<ContentId, Boolean> worldFlags,
                        Set<ContentId> discoveredFacts, Map<ContentId, Set<Tile>> exploration, long playTicks, Instant savedAt,
                        JournalNotes journal) {
        this(version, seed, shrine, player, equipment, worldFlags, discoveredFacts, exploration, playTicks, savedAt,
            journal, AbilityLoadout.DEFAULT);
    }

    public SaveSnapshot(int version, long seed, Shrine shrine, Player player,
                        Map<ContentId, ContentId> equipment, Map<ContentId, Boolean> worldFlags,
                        Set<ContentId> discoveredFacts, Map<ContentId, Set<Tile>> exploration, long playTicks, Instant savedAt,
                        JournalNotes journal, AbilityLoadout loadout) {
        this(version, seed, shrine, player, equipment, worldFlags, discoveredFacts, exploration, playTicks, savedAt,
            journal, loadout, Inventory.Snapshot.EMPTY);
    }

    public SaveSnapshot stamped(Instant time) {
        return new SaveSnapshot(version, seed, shrine, player, equipment, worldFlags, discoveredFacts, exploration,
            playTicks, Objects.requireNonNull(time), journal, loadout, inventory);
    }

    public SaveSnapshot {
        if (playTicks < -1) throw new IllegalArgumentException("Invalid playtime");
        if (version != CURRENT_VERSION) throw new IllegalArgumentException("Unsupported save version: " + version);
        Objects.requireNonNull(shrine, "shrine");
        Objects.requireNonNull(player, "player");
        equipment = Map.copyOf(equipment);
        worldFlags = Map.copyOf(worldFlags);
        discoveredFacts = Set.copyOf(discoveredFacts);
        Objects.requireNonNull(journal, "journal").validate(discoveredFacts);
        Objects.requireNonNull(loadout, "loadout");
        Objects.requireNonNull(inventory, "inventory");
        var copied = new LinkedHashMap<ContentId, Set<Tile>>();
        exploration.forEach((room, tiles) -> copied.put(room, Set.copyOf(tiles)));
        exploration = Map.copyOf(copied);
    }
}

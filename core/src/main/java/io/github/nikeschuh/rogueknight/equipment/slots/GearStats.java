package io.github.nikeschuh.rogueknight.equipment.slots;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Player;

/** Projects durable gear into combat without refilling resource pools. */
public final class GearStats {
    private int checkpointHealthLimit = Integer.MAX_VALUE;

    public CombatResources restore(Inventory inventory, CombatAttributes attributes, Player player) {
        inventory.syncEquipmentBonuses(attributes);
        var resources = new CombatResources(DerivedCombatStats.from(attributes.effective()));
        restorePool(resources.health(), player.health());
        restorePool(resources.focus(), player.focus());
        restorePool(resources.stamina(), player.stamina());
        checkpointHealthLimit = resources.health().capacity();
        return resources;
    }

    /** Rebuild from the complete loadout after a successful transaction, not from slot deltas. */
    public void rebuild(Inventory inventory, CombatAttributes attributes, CombatResources resources) {
        int previousCap = resources.health().capacity();
        inventory.syncEquipmentBonuses(attributes);
        resources.syncCapacity(DerivedCombatStats.from(attributes.effective()));
        int newCap = resources.health().capacity();
        if (newCap < previousCap) checkpointHealthLimit = Math.min(checkpointHealthLimit, newCap);
    }

    /**
     * Autosaves preserve the safe checkpoint instead of capturing transient damage. But they
     * must not restore checkpoint HP beyond a capacity that gear actually took away.
     */
    public Player capCheckpoint(Player player) {
        if (player.health() <= checkpointHealthLimit) return player;
        return new Player(player.roomId(), player.x(), player.y(), player.facing(), player.baseAttributes(),
            checkpointHealthLimit, player.focus(), player.stamina(), player.flaskCharges());
    }

    /** A successful explicit save or shrine rest writes a new authoritative HP value. */
    public void checkpointWritten() {
        checkpointHealthLimit = Integer.MAX_VALUE;
    }

    private static void restorePool(ResourcePool pool, int amount) {
        pool.drain(pool.capacity() - Math.min(pool.capacity(), amount));
    }
}

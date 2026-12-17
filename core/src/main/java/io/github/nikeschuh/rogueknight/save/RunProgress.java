package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.knowledge.JournalNotes;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode;
import java.util.List;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Player;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Tile;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Mutable run-owned persistent progress, kept separate from transient combat state. */
public final class RunProgress {
    private final SaveSnapshot base;
    private Shrine shrine;
    private AbilityLoadout loadout;
    private final Inventory inventory;
    private final AutosaveQueue autosave = new AutosaveQueue();
    private ChoiceOutcomes outcomes;
    private final Map<ContentId, Boolean> flags;
    private final Set<ContentId> discoveries;
    private final Map<ContentId, Set<Tile>> exploration = new HashMap<>();

    private final Map<ContentId, Map<ContentId, ContentId>> factSources = new HashMap<>();
    private final Map<ContentId, ContentId> seenEnemies;
    private final Set<ContentId> readEntries;

    public RunProgress(SaveSnapshot base) {
        this.base = base;
        shrine = base.shrine();
        loadout = base.loadout();
        inventory = new Inventory(base.inventory(), () -> autosave.request(AutosaveQueue.Reason.INVENTORY));
        flags = new HashMap<>(base.worldFlags());
        discoveries = new HashSet<>(base.discoveredFacts());
        base.journal().sources().forEach((fact, sources) -> factSources.put(fact, new HashMap<>(sources)));
        seenEnemies = new HashMap<>(base.journal().enemies());
        readEntries = new HashSet<>(base.journal().read());
        base.exploration().forEach((room, tiles) -> exploration.put(room, new HashSet<>(tiles)));
    }

    public Shrine shrine() { return shrine; }
    public AutosaveQueue autosave() { return autosave; }

    public boolean discover(ContentId fact) {
        if (!discoveries.add(fact)) return false;
        autosave.request(AutosaveQueue.Reason.DISCOVERY);
        return true;
    }

    public Map<ContentId, ContentId> equipment() {
        var combined = new java.util.LinkedHashMap<>(base.equipment());
        combined.putAll(inventory.equippedTemplates());
        return Map.copyOf(combined);
    }

    public Inventory inventory() { return inventory; }

    public AbilityLoadout loadout() { return loadout; }

    public void cycleLoadout(int slot, int direction) { assignLoadout(loadout.cycle(slot, direction)); }

    public void assignLoadout(AbilityLoadout next) {
        if (!java.util.Objects.requireNonNull(next, "loadout").equals(loadout)) {
            loadout = next;
            autosave.request(AutosaveQueue.Reason.LOADOUT);
        }
    }

    public Map<ContentId, Boolean> worldFlags() { return Map.copyOf(flags); }

    public boolean knowsFact(ContentId fact) { return discoveries.contains(fact); }

    public Set<ContentId> discoveries() { return Set.copyOf(discoveries); }

    public boolean observeFact(ContentId fact, ContentId source, ContentId room) {
        boolean newlyDiscovered = discover(fact);
        if (factSources.computeIfAbsent(fact, ignored -> new HashMap<>()).putIfAbsent(source, room) == null) {
            readEntries.remove(fact);
            autosave.request(AutosaveQueue.Reason.JOURNAL);
        }
        return newlyDiscovered;
    }

    public boolean observeEnemy(ContentId enemy, ContentId room) {
        if (seenEnemies.putIfAbsent(enemy, room) != null) return false;
        autosave.request(AutosaveQueue.Reason.JOURNAL);
        return true;
    }

    public boolean readEntry(ContentId id) {
        if ((!discoveries.contains(id) && !seenEnemies.containsKey(id)) || !readEntries.add(id)) return false;
        autosave.request(AutosaveQueue.Reason.JOURNAL);
        return true;
    }

    public void markEntryUnread(ContentId id) {
        if (readEntries.remove(id)) autosave.request(AutosaveQueue.Reason.JOURNAL);
    }

    public JournalNotes journal() { return new JournalNotes(factSources, seenEnemies, readEntries); }

    public ChoiceOutcomes outcomes() {
        if (outcomes == null) outcomes = ChoiceOutcomes.from(flags);
        return outcomes;
    }

    public boolean commitChoice(ContentId decision, ContentId option) {
        if (!ChoiceOutcomes.parent(option).filter(decision::equals).isPresent()) {
            throw new IllegalArgumentException("Outcome must be a child of its choice ID");
        }
        if (!claimFlag(decision)) return false;
        setFlag(option);
        autosave.request(AutosaveQueue.Reason.CHOICE);
        return true;
    }

    /** The receipt, selected reply, and durable effects are all written in the same snapshot. */
    public boolean commitDialogueChoice(DialogueNode node, DialogueNode.Reply reply) {
        if (!node.replies().contains(reply)) throw new IllegalArgumentException("Reply does not belong to node");
        return commitDialogueEffects(node.choiceId(), node.optionId(reply), reply.effects());
    }

    public boolean applyDialogueEntry(DialogueNode node) {
        return !node.effects().isEmpty() && commitDialogueEffects(DialogueNode.entryEffectId(node.id()), null, node.effects());
    }

    private boolean commitDialogueEffects(ContentId receipt, ContentId option, List<DialogueNode.Effect> effects) {
        if (flag(receipt)) return false;
        // Stage before publishing so no effect or receipt can appear in a partial autosave.
        var nextFlags = new HashMap<>(flags);
        var nextFacts = new HashSet<>(discoveries);
        nextFlags.put(receipt, true);
        if (option != null) nextFlags.put(option, true);
        for (var effect : effects) {
            switch (effect.kind()) {
                case SET_FLAG -> nextFlags.put(effect.id(), true);
                case CLEAR_FLAG -> nextFlags.put(effect.id(), false);
                case REVEAL_FACT -> nextFacts.add(effect.id());
            }
        }
        outcomes = null;
        flags.clear();
        flags.putAll(nextFlags);
        discoveries.clear();
        discoveries.addAll(nextFacts);
        autosave.request(AutosaveQueue.Reason.CHOICE);
        return true;
    }

    public boolean awardWitnessSeal(ContentId seal) {
        if (!seal.value().contains(":witness-seal/")) throw new IllegalArgumentException("Expected witness seal ID");
        if (!claimFlag(seal)) return false;
        autosave.request(AutosaveQueue.Reason.WITNESS_SEAL);
        return true;
    }

    public void clearDungeon(ContentId clearFlag) {
        if (claimFlag(clearFlag)) autosave.request(AutosaveQueue.Reason.DUNGEON_CLEAR);
    }
    /** A stable reward/choice flag can be claimed only once in this run. */
    public boolean claimFlag(ContentId id) {
        outcomes = null;
        return !Boolean.TRUE.equals(flags.put(id, true));
    }

    public void activateShrine(Shrine checkpoint) { shrine = checkpoint; }
    public void setFlag(ContentId id) {
        outcomes = null;
        flags.put(id, true);
    }
    public boolean dialogueFlag(ContentId id, boolean enabled) {
        if (flag(id) == enabled) return false;
        outcomes = null;
        flags.put(id, enabled);
        autosave.request(AutosaveQueue.Reason.CHOICE);
        return true;
    }

    public boolean flag(ContentId id) { return flags.getOrDefault(id, false); }

    public boolean visited(ContentId room) { return exploration.containsKey(room); }

    public boolean visitedTile(ContentId room, int x, int y) {
        return x >= 0 && y >= 0 && exploration.getOrDefault(room, Set.of()).contains(new Tile(x, y));
    }

    /** Map-local landmark receipts are separate from authored story facts. */
    public boolean discoverLandmark(ContentId id) {
        if (!id.value().startsWith("rogueknight:landmark/")) {
            throw new IllegalArgumentException("Expected a map-scoped landmark receipt");
        }
        if (flag(id) || !claimFlag(id)) return false;
        autosave.request(AutosaveQueue.Reason.DISCOVERY);
        return true;
    }

    /** Persist the first arrival at a main-route room, even without an immediate manual save. */
    public boolean visitStoryRoom(ContentId room) {
        if (exploration.putIfAbsent(room, new HashSet<>()) != null) return false;
        autosave.request(AutosaveQueue.Reason.STORY_ARRIVAL);
        return true;
    }

    public static ContentId roomClearFlag(ContentId room) {
        return new ContentId("rogueknight:flag/room-cleared/" + room.value().replace(':', '/'));
    }

    public void visit(ContentId room, int x, int y) {
        exploration.computeIfAbsent(room, key -> new HashSet<>()).add(new Tile(x, y));
    }

    public SaveSnapshot snapshot(Player player, long ticksSinceLoad) {
        return snapshotAtShrine(player, ticksSinceLoad, shrine);
    }

    /** Merge campaign progress into the last safe save without capturing an unfinished fight. */
    public SaveSnapshot autosaveSnapshot(SaveSnapshot anchor, long ticksSinceLoad) {
        return snapshotAtShrine(anchor.player(), ticksSinceLoad, shrine);
    }

    public SaveSnapshot snapshotAtShrine(Player player, long ticksSinceLoad, Shrine checkpoint) {
        long prior = Math.max(0, base.playTicks());
        long playTicks = ticksSinceLoad > Long.MAX_VALUE - prior ? Long.MAX_VALUE : ticksSinceLoad + prior;
        return new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, base.seed(), checkpoint, player, base.equipment(), flags,
            discoveries, exploration, playTicks, null, journal(), loadout, inventory.snapshot());
    }
}

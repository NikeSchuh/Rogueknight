package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Player;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Tile;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.Set;

/** Three fixed, separately validated slots. A slot never writes another slot's primary or backup. */
public final class SaveSlots {
    public static final int COUNT = 3;
    public static final ContentId OPENING_SHRINE = new ContentId("rogueknight:shrine/lantern-shrine");
    public record Summary(int number, ContentId room, long playTicks, Instant savedAt, SaveNotice notice) {
        public boolean occupied() { return room != null || notice.blocksPlay(); }
    }

    private final List<SaveStore> stores;
    private final Clock clock;

    public SaveSlots(Path firstFile, Clock clock) {
        var path = firstFile.toAbsolutePath().normalize();
        String name = path.getFileName().toString();
        int extension = name.lastIndexOf('.');
        String stem = extension > 0 ? name.substring(0, extension) : name;
        // A fixed .json extension for siblings prevents overlap with another slot's .bak path.
        stores = List.of(new SaveStore(path), new SaveStore(path.resolveSibling(stem + "-2.json")),
            new SaveStore(path.resolveSibling(stem + "-3.json")));
        this.clock = clock;
    }

    public Optional<SaveStore.Loaded> load(int slot) throws IOException { return store(slot).load(); }
    public void write(int slot, SaveSnapshot snapshot) throws IOException { store(slot).write(snapshot.stamped(clock.instant())); }

    public synchronized SaveSnapshot openOrCreate(int slot, SaveSnapshot starter) throws IOException {
        var result = load(slot);
        if (result.isPresent()) return result.get().snapshot();
        var initial = starter.stamped(clock.instant());
        store(slot).create(initial);
        return initial;
    }

    /** Creates only an empty slot; never opens or replaces an existing run. */
    public SaveSnapshot createNew(int slot, SaveSnapshot starter) throws IOException {
        var initial = starter.stamped(clock.instant());
        store(slot).create(initial);
        return initial;
    }

    public SaveStore.Revision revision(int slot) throws IOException { return store(slot).revision(); }

    public SaveSnapshot overwrite(int slot, SaveSnapshot starter, SaveStore.Revision confirmed) throws IOException {
        var initial = starter.stamped(clock.instant());
        store(slot).overwrite(initial, confirmed);
        return initial;
    }

    public void delete(int slot, SaveStore.Revision confirmed) throws IOException { store(slot).delete(confirmed); }

    public List<Summary> list() { return list(player -> true); }

    public List<Summary> list(Predicate<Player> playable) {
        var rows = new ArrayList<Summary>(COUNT);
        for (int number = 1; number <= COUNT; number++) {
            var store = store(number);
            try {
                var loaded = store.load().orElse(null);
                if (loaded == null) rows.add(new Summary(number, null, -1, null, SaveNotice.EMPTY));
                else {
                    var snapshot = loaded.snapshot();
                    Instant stamp = snapshot.savedAt();
                    if (stamp == null) stamp = store.modifiedAt(loaded.source());
                    var notice = playable.test(snapshot.player()) ? SaveNotice.forLoaded(loaded) : SaveNotice.UNAVAILABLE_LOCATION;
                    rows.add(new Summary(number, snapshot.player().roomId(), snapshot.playTicks(), stamp, notice));
                }
            } catch (IOException error) {
                rows.add(new Summary(number, null, -1, null, SaveNotice.failure(error)));
            }
        }
        return List.copyOf(rows);
    }

    public static SaveSnapshot newRun(long seed, ContentId startingRoom, double x, double y) {
        var base = CombatAttributes.ROWAN_BASE;
        var caps = DerivedCombatStats.from(base);
        var player = new Player(startingRoom, x, y, ActorFacing.SOUTH, base,
            caps.maxHealth(), caps.focusCapacity(), CombatResources.BASE_STAMINA, 3);
        return new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, seed, new Shrine(startingRoom, OPENING_SHRINE),
            player, Map.of(new ContentId("rogueknight:slot/weapon"), new ContentId("rogueknight:item/starter-sword")),
            Map.of(), Set.of(), Map.of(startingRoom, Set.of(new Tile((int) x / 16, (int) y / 16))), 0, null);
    }

    private SaveStore store(int slot) {
        if (slot < 1 || slot > COUNT) throw new IllegalArgumentException("Unknown save slot " + slot);
        return stores.get(slot - 1);
    }
}

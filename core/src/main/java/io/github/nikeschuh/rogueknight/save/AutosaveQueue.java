package io.github.nikeschuh.rogueknight.save;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;

/** Coalesces progression events on the game thread. Failed writes leave work pending. */
public final class AutosaveQueue {
    public enum Reason { CHOICE, DISCOVERY, DUNGEON_CLEAR, JOURNAL, STORY_ARRIVAL, WITNESS_SEAL, LOADOUT, INVENTORY }

    @FunctionalInterface
    public interface Writer { void write(SaveSnapshot snapshot) throws IOException; }

    private final Set<Reason> pending = EnumSet.noneOf(Reason.class);

    void request(Reason reason) { pending.add(reason); }

    public boolean pending() { return !pending.isEmpty(); }

    public boolean flush(Supplier<SaveSnapshot> snapshot, Writer writer) throws IOException {
        if (!pending()) return false;
        writer.write(snapshot.get());
        saved();
        return true;
    }

    /** A successful manual save already includes the queued progression. */
    public void saved() { pending.clear(); }
}

package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.Optional;

/** Links confirmed gameplay outcomes to learnable bestiary notes. Never consulted by combat. */
public final class BestiaryCounters {
    private static final ContentId BELLGUARD = new ContentId("rogueknight:enemy/bellguard");
    private static final ContentId DODGE_SWEEP = new ContentId("rogueknight:fact/bellguard-sweep-dodge");
    private static final ContentId DODGE_SOURCE = new ContentId("rogueknight:source/bellguard-sweep-dodged");

    private BestiaryCounters() {}

    public static boolean recordCleanSweepDodge(RunProgress run, ContentId enemy, ContentId room) {
        if (!BELLGUARD.equals(enemy)) return false;
        run.observeEnemy(enemy, room);
        if (!run.observeFact(DODGE_SWEEP, DODGE_SOURCE, room)) return false;
        run.markEntryUnread(enemy);
        return true;
    }

    static boolean bestiaryOnly(ContentId fact) { return DODGE_SWEEP.equals(fact); }

    static Optional<FactRecord> revealed(ContentCatalog catalog, RunProgress run, ContentId enemy) {
        if (!BELLGUARD.equals(enemy) || !run.discoveries().contains(DODGE_SWEEP)) return Optional.empty();
        return catalog.fact(DODGE_SWEEP);
    }
}

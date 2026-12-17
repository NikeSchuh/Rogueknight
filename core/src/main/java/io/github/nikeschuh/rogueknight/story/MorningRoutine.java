package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.Set;

/** Resolves the cottage's scene entries against the choices already recorded in this save. */
public final class MorningRoutine {
    public static final ContentId BEDSIDE = id("choice/bedside-dream");
    public static final ContentId KIT = id("choice/elin-investigation-kit");
    public static final ContentId WAKE = id("dialogue/bedside/wake");
    public static final ContentId PLANS = id("dialogue/morning/plans");
    public static final ContentId DOOR = id("dialogue/cottage/door");
    public static final ContentId WAIT_ELIN = id("dialogue/cottage/door-before-bedside");
    public static final ContentId WAIT_KIT = id("dialogue/cottage/door-before-kit");
    public static final ContentId HAND_BELL = id("choice/elin-investigation-kit/handbell");
    public static final ContentId CHALK = id("choice/elin-investigation-kit/chalk");
    public static final ContentId EXCHANGE_FINISHED = id("flag/cottage-morning-finished");

    private static final Set<ContentId> BEDSIDE_REPLIES = Set.of(
        id("choice/bedside-dream/confide"), id("choice/bedside-dream/dismiss"), id("choice/bedside-dream/ask-bell"));

    private MorningRoutine() {}

    public static ContentId entry(ContentId requested, RunProgress run) {
        boolean bedsideDone = run.outcomes().selected(BEDSIDE).filter(BEDSIDE_REPLIES::contains).isPresent();
        var tool = run.outcomes().selected(KIT).filter(option -> option.equals(HAND_BELL) || option.equals(CHALK));
        if (DOOR.equals(requested)) {
            // Keep a departure that was already committed by an earlier game version.
            if (run.outcomes().test(CottageInspections.LEAVE)) return DOOR;
            if (!bedsideDone) return WAIT_ELIN;
            return tool.isPresent() && run.flag(EXCHANGE_FINISHED) ? DOOR : WAIT_KIT;
        }
        if (!WAKE.equals(requested) || !bedsideDone || run.flag(EXCHANGE_FINISHED)) return requested;
        if (tool.isEmpty()) return PLANS;
        return tool.get().equals(HAND_BELL) ? id("dialogue/morning/handbell-elin") : id("dialogue/morning/chalk-elin");
    }

    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }
}

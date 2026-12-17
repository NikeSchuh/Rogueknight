package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import java.util.ArrayList;
import java.util.List;

/** A read-only view of the current playable story chapter. No duplicated quest state is saved. */
public final class StoryObjectives {
    public enum Main {
        COTTAGE_ELIN("Speak to Elin", "Elin is waiting beside the bed."),
        COTTAGE_KIT("Plan with Elin", "Ask Elin what she should bring for her investigation."),
        COTTAGE_MORNING("Leave the cottage", "Use the sunlit door when you are ready."),
        REACH_COURTYARD("Reach Ashwick Courtyard", "Take the main door at the south end of Ashwick Entry."),
        CLEAR_WATCH("Clear the Ashwick watch", "Defeat the watch in Ashwick Courtyard to secure Elin's trail."),
        ASHWICK_CLEAR("Ashwick route clear", "You cleared the watch. The next chapter is not open in this build.");

        private final String title;
        private final String direction;
        Main(String title, String direction) { this.title = title; this.direction = direction; }
        public String title() { return title; }
        public String direction() { return direction; }
    }

    public record Lead(String title, String direction) {}
    public record View(Main main, List<Lead> optional) {
        public View { optional = List.copyOf(optional); }
    }

    private static final ContentId KIT = new ContentId("rogueknight:choice/elin-investigation-kit");
    private static final ContentId BEDSIDE = new ContentId("rogueknight:choice/bedside-dream");
    private static final ContentId WATCH_SEAL = new ContentId("rogueknight:fact/ashwick-defaced-watch-seal");
    private static final ContentId ELIN_MEMORY = new ContentId("rogueknight:flag/elin-explained-thread");

    private StoryObjectives() {}

    public static Main main(RunProgress run, ContentId room) {
        if (RoomTravel.COTTAGE.equals(room)) {
            if (!run.flag(BEDSIDE)) return Main.COTTAGE_ELIN;
            return run.flag(KIT) ? Main.COTTAGE_MORNING : Main.COTTAGE_KIT;
        }
        return main(run);
    }

    public static Main main(RunProgress run) {
        if (run.flag(RunProgress.roomClearFlag(RoomTravel.COURTYARD))) return Main.ASHWICK_CLEAR;
        return run.visited(RoomTravel.COURTYARD) ? Main.CLEAR_WATCH : Main.REACH_COURTYARD;
    }

    public static View view(RunProgress run, ContentId room) {
        return RoomTravel.COTTAGE.equals(room) ? new View(main(run, room), List.of()) : view(run);
    }

    public static View view(RunProgress run) {
        var leads = new ArrayList<Lead>();
        if (!run.knowsFact(WATCH_SEAL)) {
            leads.add(new Lead("Look for the watch markings",
                "Inspect the tablet in Ashwick Entry or the plaque by the courtyard's west path."));
        }
        if (run.visited(RoomTravel.COURTYARD) && !run.flag(ELIN_MEMORY)) {
            leads.add(new Lead("Investigate the red thread",
                "Look for a red thread west of the courtyard's central path."));
        }
        return new View(main(run), leads);
    }
}

package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.story.StoryObjectives.Main.*;
import static org.junit.jupiter.api.Assertions.*;

class StoryObjectivesTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    @Test
    void optionalLeadDoesNotAdvanceMainRouteAndArrivalSurvivesAutosave() {
        var base = SaveSlots.newRun(95, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(base);
        assertEquals(REACH_COURTYARD, StoryObjectives.main(run));
        assertEquals(1, StoryObjectives.view(run).optional().size());
        run.discover(id("fact/ashwick-defaced-watch-seal"));
        assertTrue(StoryObjectives.view(run).optional().isEmpty());
        assertEquals(REACH_COURTYARD, StoryObjectives.main(run));
        run.autosave().saved();

        assertTrue(run.visitStoryRoom(RoomTravel.COURTYARD));
        assertTrue(run.autosave().pending());
        assertEquals(CLEAR_WATCH, StoryObjectives.main(run));
        var stored = SaveCodec.decode(SaveCodec.encode(run.autosaveSnapshot(base, 12)));
        assertEquals(RoomTravel.ENTRY, stored.player().roomId(), "arrival is not a new safe spawn");
        var loaded = new RunProgress(stored);
        assertEquals(CLEAR_WATCH, StoryObjectives.main(loaded));
        assertFalse(loaded.visitStoryRoom(RoomTravel.COURTYARD));
        assertFalse(loaded.autosave().pending());
    }

    @Test
    void completingTheMainRouteDoesNotRequireAnyCluesOrInventANextRoom() {
        var base = SaveSlots.newRun(95, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(base);
        run.commitChoice(id("choice/ashwick-brazier"), id("choice/ashwick-brazier/bank"));
        assertEquals(REACH_COURTYARD, StoryObjectives.main(run));
        run.visitStoryRoom(RoomTravel.COURTYARD);
        assertEquals(2, StoryObjectives.view(run).optional().size());
        run.clearDungeon(RunProgress.roomClearFlag(RoomTravel.COURTYARD));
        assertEquals(ASHWICK_CLEAR, StoryObjectives.main(run));
        assertEquals(2, StoryObjectives.view(run).optional().size());

        run.dialogueFlag(id("flag/elin-explained-thread"), true);
        assertEquals(1, StoryObjectives.view(run).optional().size());
        var loaded = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.snapshot(base.player(), 30))));
        assertEquals(ASHWICK_CLEAR, StoryObjectives.main(loaded));
        assertTrue(loaded.discoveries().isEmpty());
    }
}

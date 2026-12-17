package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.dialogue.DialogueConversation;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class MorningRoutineTest {
    @Test void allSixMorningRoutesGateDoorAcrossPartialReloadAndKeepBothDecisions() {
        var catalog = ContentLoader.loadBundled();
        var original = SaveSlots.newRun(73, RoomTravel.COTTAGE, 120, 60);
        var bedsideOptions = List.of("confide", "dismiss", "ask-bell");
        var kitOptions = List.of(MorningRoutine.HAND_BELL, MorningRoutine.CHALK);

        for (int bedside = 0; bedside < bedsideOptions.size(); bedside++) {
            for (int kit = 0; kit < kitOptions.size(); kit++) {
                var run = new RunProgress(original);
                assertEquals(MorningRoutine.WAIT_ELIN, MorningRoutine.entry(MorningRoutine.DOOR, run));
                var inspected = new DialogueConversation(catalog, MorningRoutine.entry(MorningRoutine.DOOR, run), run);
                assertEquals(List.of("End conversation"), inspected.page().replies());
                assertFalse(inspected.confirm(0));
                assertFalse(run.autosave().pending());
                assertEquals(StoryObjectives.Main.COTTAGE_ELIN, StoryObjectives.main(run, RoomTravel.COTTAGE));
                // Even a direct conversation cannot skip the authored gate.
                assertEquals(List.of("End conversation"), new DialogueConversation(catalog, MorningRoutine.DOOR, run).page().replies());

                var bedsideScene = new DialogueConversation(catalog, MorningRoutine.entry(MorningRoutine.WAKE, run), run);
                for (int line = 0; line < 9; line++) assertTrue(bedsideScene.confirm(0));
                assertTrue(bedsideScene.confirm(bedside));
                run = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.autosaveSnapshot(original, 1))));
                assertEquals(MorningRoutine.WAIT_KIT, MorningRoutine.entry(MorningRoutine.DOOR, run));
                assertEquals(StoryObjectives.Main.COTTAGE_KIT, StoryObjectives.main(run, RoomTravel.COTTAGE));
                assertEquals(MorningRoutine.PLANS, MorningRoutine.entry(MorningRoutine.WAKE, run));

                var morningScene = new DialogueConversation(catalog, MorningRoutine.entry(MorningRoutine.WAKE, run), run);
                assertTrue(morningScene.confirm(0));
                assertTrue(morningScene.confirm(kit));
                run = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.autosaveSnapshot(original, 2))));
                assertEquals(MorningRoutine.WAIT_KIT, MorningRoutine.entry(MorningRoutine.DOOR, run),
                    "Quitting on Elin's final line does not count as finishing the exchange");
                assertEquals(morningScene.currentNode(), MorningRoutine.entry(MorningRoutine.WAKE, run),
                    "Resume the chosen tool's response, not the original prompt");
                var end = new DialogueConversation(catalog, MorningRoutine.entry(MorningRoutine.WAKE, run), run);
                assertFalse(end.confirm(0));
                run = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.autosaveSnapshot(original, 3))));
                assertEquals(MorningRoutine.DOOR, MorningRoutine.entry(MorningRoutine.DOOR, run));
                assertEquals(StoryObjectives.Main.COTTAGE_MORNING, StoryObjectives.main(run, RoomTravel.COTTAGE));

                var door = new DialogueConversation(catalog, MorningRoutine.entry(MorningRoutine.DOOR, run), run);
                assertEquals(List.of("Leave for Ashwick"), door.page().replies());
                assertFalse(CottageInspections.departureConfirmed(RoomTravel.COTTAGE, run));
                assertFalse(door.confirm(0));
                assertTrue(CottageInspections.departureConfirmed(RoomTravel.COTTAGE, run));
                assertFalse(CottageInspections.departureConfirmed(RoomTravel.ENTRY, run));
                assertEquals(kitOptions.get(kit), run.outcomes().selected(MorningRoutine.KIT).orElseThrow());
                assertEquals(new ContentId(MorningRoutine.BEDSIDE.value() + "/" + bedsideOptions.get(bedside)),
                    run.outcomes().selected(MorningRoutine.BEDSIDE).orElseThrow());
            }
        }
    }

    @Test void legacyCommittedDepartureIsNotTrappedInCottage() {
        var run = new RunProgress(SaveSlots.newRun(73, RoomTravel.COTTAGE, 120, 60));
        assertTrue(run.commitChoice(CottageInspections.DEPARTURE, CottageInspections.LEAVE));
        assertEquals(MorningRoutine.DOOR, MorningRoutine.entry(MorningRoutine.DOOR, run));
        assertTrue(CottageInspections.departureConfirmed(RoomTravel.COTTAGE, run));
    }
}

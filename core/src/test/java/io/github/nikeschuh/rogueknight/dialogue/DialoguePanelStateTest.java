package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import org.junit.jupiter.api.Test;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import java.util.List;

import static com.badlogic.gdx.Input.Keys.ENTER;
import static org.junit.jupiter.api.Assertions.*;

class DialoguePanelStateTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    @Test
    void firstPressCompletesLineAndHeldKeyDoesNotConfirm() {
        var input = new ActionInput();
        input.focus(ActionInput.Focus.DIALOGUE);
        var page = new DialoguePanelState.Page(id("speaker/rowan"), "Rowan", "Watch the lantern.", List.of("Yes"));
        var state = new DialoguePanelState(page);
        state.advance(.2);
        assertEquals("Wa", state.text(10));
        assertEquals(page.line(), state.text(0));
        input.keyDown(ENTER);
        assertTrue(input.takePress(ActionInput.Action.CONFIRM));
        assertEquals(DialoguePanelState.REVEAL_ONLY, state.confirm(0, 10));
        input.suppressUntilRelease();
        input.keyDown(ENTER);
        assertFalse(input.takePress(ActionInput.Action.CONFIRM));
        input.keyUp(ENTER);
        input.keyDown(ENTER);
        assertTrue(input.takePress(ActionInput.Action.CONFIRM));
        assertEquals(0, state.confirm(0, 10));
        state.open(page);
        assertFalse(state.revealed(10));
    }

    @Test
    void scrollAndKeyboardCanReachTheLastReplyAndCannotLeaveTheRange() {
        var state = new DialoguePanelState(new DialoguePanelState.Page(id("speaker/rowan"), "Rowan",
            "A question", List.of("One", "Two", "Three", "Four", "Five", "Six")));
        state.move(5, 3);
        assertEquals(3, state.first(3));
        assertEquals(5, state.selected());
        state.scroll(-2, 3);
        assertEquals(1, state.first(3));
        assertEquals(3, state.selected());
        state.scroll(80, 3);
        assertEquals(3, state.first(3));
        assertEquals("Six", state.option(5));
        assertEquals(5, state.confirm(5, 0));
    }

    @Test
    void conversationRenderingIsPureAndEffectsRunOnlyOnEntryOrSelection() {
        var run = new RunProgress(SaveSlots.newRun(92, RoomTravel.ENTRY, 224, 64));
        run.discover(id("fact/ashwick-brazier"));
        run.commitChoice(id("choice/ashwick-brazier"), id("choice/ashwick-brazier/bank"));
        run.autosave().saved();
        var graph = new DialogueConversation(ContentLoader.loadBundled(), id("dialogue/hearth-thread/ask"), run);
        assertEquals(5, graph.page().replies().size());
        assertEquals("Sir Rowan", graph.page().speaker());
        assertFalse(run.autosave().pending());
        assertTrue(graph.confirm(0));
        assertEquals("Princess Elin", graph.page().speaker());
        assertTrue(run.knowsFact(id("fact/elin-hearth-signal")));
        assertFalse(graph.confirm(0));
    }
}

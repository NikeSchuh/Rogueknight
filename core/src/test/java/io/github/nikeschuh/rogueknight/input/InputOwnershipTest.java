package io.github.nikeschuh.rogueknight.input;

import com.badlogic.gdx.Input;
import org.junit.jupiter.api.Test;
import static io.github.nikeschuh.rogueknight.input.ActionInput.Action.*;
import static io.github.nikeschuh.rogueknight.input.ActionInput.Focus.*;
import static org.junit.jupiter.api.Assertions.*;

class InputOwnershipTest {
    @Test
    void resumeClickIsOnlyAMenuEventAndCannotAttackUntilReleased() {
        var input = new ActionInput();
        input.focus(MENU);
        input.touchDown(400, 180, 0, Input.Buttons.LEFT);
        assertEquals(new ActionInput.Aim(400, 180), input.takeMenuClick().orElseThrow());
        assertFalse(input.takePress(ATTACK));
        assertFalse(input.held(ATTACK));
        input.focus(GAMEPLAY);
        input.touchDragged(410, 180, 0);
        input.touchDown(410, 180, 0, Input.Buttons.LEFT);
        assertFalse(input.takePress(ATTACK));
        input.touchUp(410, 180, 0, Input.Buttons.LEFT);
        input.touchDown(410, 180, 0, Input.Buttons.LEFT);
        assertTrue(input.takePress(ATTACK));
        assertTrue(input.takeMenuClick().isEmpty());
    }

    @Test
    void closingAMenuAboveDialogueDoesNotAlsoConfirmOrSkipThatDialogue() {
        var input = new ActionInput();
        input.focus(DIALOGUE);
        input.focus(MENU);
        input.keyDown(Input.Keys.ENTER);
        assertTrue(input.takePress(CONFIRM));
        input.touchDown(400, 180, 0, Input.Buttons.LEFT);
        input.focus(DIALOGUE);
        input.keyDown(Input.Keys.ENTER);
        assertFalse(input.takePress(CONFIRM));
        assertTrue(input.takeMenuClick().isEmpty());
        input.keyUp(Input.Keys.ENTER);
        input.keyDown(Input.Keys.ENTER);
        assertTrue(input.takePress(CONFIRM));
    }

    @Test
    void dismissingAChildPanelCannotAlsoSpendAPointInItsParent() {
        var input = new ActionInput();
        input.focus(MENU);
        int points = 1;
        input.keyDown(Input.Keys.ESCAPE);
        input.touchDown(210, 250, 0, Input.Buttons.LEFT);
        input.keyDown(Input.Keys.ENTER);
        assertTrue(input.takeMenuBack());
        input.suppressUntilRelease(); // child panel hands focus to its parent, another menu
        if (input.takeMenuClick().isPresent() || input.takePress(CONFIRM)) points--;
        assertEquals(1, points);
        input.touchDown(210, 250, 0, Input.Buttons.LEFT);
        assertTrue(input.takeMenuClick().isEmpty());
        input.touchUp(210, 250, 0, Input.Buttons.LEFT);
        input.touchDown(210, 250, 0, Input.Buttons.LEFT);
        if (input.takeMenuClick().isPresent()) points--;
        assertEquals(0, points, "a fresh press can still activate the parent");
    }

    @Test
    void gameplayPressesDoNotEscapeFromAMenuEvenWhenHeldAcrossRefocus() {
        var input = new ActionInput();
        input.focus(MENU);
        input.keyDown(Input.Keys.J);
        input.keyDown(Input.Keys.W);
        assertFalse(input.takePress(ATTACK));
        assertEquals(0, input.walkY());
        input.windowFocused(false);
        input.windowFocused(true);
        input.resyncPhysical(key -> key == Input.Keys.J, button -> false);
        input.focus(GAMEPLAY);
        input.keyDown(Input.Keys.J);
        assertFalse(input.takePress(ATTACK));
        input.keyUp(Input.Keys.J);
        input.keyDown(Input.Keys.J);
        assertTrue(input.takePress(ATTACK));
        input.keyDown(Input.Keys.W);
        assertEquals(1, input.walkY(), "W was released outside the window");
    }
}

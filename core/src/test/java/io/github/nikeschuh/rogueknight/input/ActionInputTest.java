package io.github.nikeschuh.rogueknight.input;

import com.badlogic.gdx.Input;
import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.input.ActionInput.Action.*;
import static org.junit.jupiter.api.Assertions.*;

final class ActionInputTest {
    @Test
    void focusLossClearsHeldKeysButtonsAimAndPendingActions() {
        var input = new ActionInput();
        input.keyDown(Input.Keys.W);
        input.keyDown(Input.Keys.E);
        input.keyDown(Input.Keys.SPACE);
        input.touchDown(80, 90, 0, Input.Buttons.LEFT);
        assertEquals(1, input.walkY());
        assertTrue(input.held(ATTACK));
        assertEquals(new ActionInput.Aim(80, 90), input.aim().orElseThrow());

        input.windowFocused(false);
        assertFalse(input.active());
        assertEquals(0, input.walkY());
        assertFalse(input.held(ATTACK));
        assertFalse(input.takePress(INTERACT));
        assertFalse(input.takePress(DODGE));
        assertFalse(input.takePress(ATTACK));
        assertTrue(input.aim().isEmpty());
        assertFalse(input.keyDown(Input.Keys.W));
        assertFalse(input.mouseMoved(100, 100));

        input.windowFocused(true);
        assertEquals(0, input.walkY());
        assertTrue(input.aim().isEmpty());
        input.keyUp(Input.Keys.W);
        input.keyDown(Input.Keys.W);
        assertEquals(1, input.walkY());
    }

    @Test
    void alternativeBindingsShareStateAndRepeatDoesNotCreateAnotherPress() {
        var input = new ActionInput();
        input.keyDown(Input.Keys.A);
        input.keyDown(Input.Keys.LEFT);
        assertEquals(-1, input.walkX());
        input.keyUp(Input.Keys.A);
        assertEquals(-1, input.walkX());
        input.keyUp(Input.Keys.LEFT);
        assertEquals(0, input.walkX());

        input.keyDown(Input.Keys.J);
        assertTrue(input.takePress(ATTACK));
        input.keyDown(Input.Keys.J);
        input.touchDown(12, 14, 0, Input.Buttons.LEFT);
        assertFalse(input.takePress(ATTACK));
        input.keyUp(Input.Keys.J);
        assertTrue(input.held(ATTACK));
        input.touchUp(12, 14, 0, Input.Buttons.LEFT);
        assertFalse(input.held(ATTACK));
    }

    @Test
    void lifecycleAndWindowFocusGatesAreIndependent() {
        var input = new ActionInput();
        input.keyDown(Input.Keys.ESCAPE);
        assertTrue(input.takePress(PAUSE));
        input.lifecycleRunning(false);
        input.windowFocused(false);
        input.windowFocused(true);
        assertFalse(input.active());
        input.lifecycleRunning(true);
        assertTrue(input.active());
        assertFalse(input.held(PAUSE));
        input.focus(ActionInput.Focus.MENU);
        input.keyDown(Input.Keys.ENTER);
        assertTrue(input.takePress(CONFIRM));
    }
    @Test
    void heldMenuConfirmCannotRepeatAcrossScreenChanges() {
        var input = new ActionInput();
        input.focus(ActionInput.Focus.MENU);
        input.keyDown(Input.Keys.ENTER);
        assertTrue(input.takePress(CONFIRM));
        input.suppressUntilRelease();
        for (int repeat = 0; repeat < 20; repeat++) {
            input.keyDown(Input.Keys.ENTER);
            assertFalse(input.takePress(CONFIRM));
        }
        input.keyUp(Input.Keys.ENTER);
        input.focus(ActionInput.Focus.MENU);
        input.keyDown(Input.Keys.ENTER);
        assertTrue(input.takePress(CONFIRM));
        assertFalse(input.takePress(CONFIRM));
    }

    @Test
    void releasingSuppressedAliasDoesNotClearFreshMovementInput() {
        var input = new ActionInput();
        input.keyDown(Input.Keys.A);
        input.suppressUntilRelease();
        assertEquals(0, input.walkX());
        input.keyDown(Input.Keys.LEFT);
        input.keyUp(Input.Keys.A);
        assertEquals(-1, input.walkX());
        input.keyUp(Input.Keys.LEFT);
        assertEquals(0, input.walkX());
    }
}

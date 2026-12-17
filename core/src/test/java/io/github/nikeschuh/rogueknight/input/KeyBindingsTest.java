package io.github.nikeschuh.rogueknight.input;

import com.badlogic.gdx.Input.Keys;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class KeyBindingsTest {
    @Test
    void conflictsAndReservedKeysDoNotStealBindings() {
        var keys = new KeyBindings();
        assertTrue(keys.bind(Control.INTERACT, Keys.H).contains("Healing flask"));
        assertTrue(keys.bind(Control.INTERACT, Keys.ENTER).contains("reserved"));
        assertTrue(keys.bind(Control.INTERACT, 999).contains("not a supported key"));
        assertEquals(Keys.E, keys.key(Control.INTERACT));
        assertEquals(Keys.H, keys.key(Control.HEAL));
        assertEquals("", keys.bind(Control.INTERACT, Keys.R));
        assertEquals("R", keys.label(Control.INTERACT));
        keys.restoreDefaults();
        assertEquals("E", keys.label(Control.INTERACT));
    }

    @Test
    void aCapturedKeyCannotTriggerAnActionUntilItIsReleased() {
        var input = new ActionInput();
        input.keyDown(Keys.ENTER);
        input.beginKeyCapture();
        input.keyDown(Keys.ENTER);
        assertTrue(input.takeCapturedKey().isEmpty(), "opening key was still held");
        input.keyUp(Keys.ENTER);
        input.keyDown(Keys.R);
        assertEquals(Keys.R, input.takeCapturedKey().orElseThrow());
        assertEquals("", input.bindings().bind(Control.INTERACT, Keys.R));
        input.endKeyCapture();
        input.keyDown(Keys.R);
        assertFalse(input.takePress(Action.INTERACT));
        input.keyUp(Keys.R);
        input.keyDown(Keys.E);
        assertFalse(input.takePress(Action.INTERACT));
        input.keyDown(Keys.R);
        assertTrue(input.takePress(Action.INTERACT));
    }

    @Test
    void reboundPauseDoesNotRemoveEscapeAsMenuBackAndArrowsStayAvailable() {
        var input = new ActionInput();
        assertEquals("", input.bindings().bind(Control.PAUSE, Keys.P));
        assertEquals("", input.bindings().bind(Control.UP, Keys.R));
        input.focus(ActionInput.Focus.MENU);
        input.keyDown(Keys.ESCAPE);
        assertFalse(input.takePress(Action.PAUSE));
        assertTrue(input.takeMenuBack());
        input.focus(ActionInput.Focus.GAMEPLAY);
        input.keyDown(Keys.P);
        assertTrue(input.takePress(Action.PAUSE));
        input.keyDown(Keys.UP);
        assertEquals(1, input.walkY());
    }

    @Test
    void addingInventoryKeepsLegacyBindingsAndUsesAFreeKey() {
        var keys = new KeyBindings();
        keys.load(control -> control == Control.UP ? Keys.I : control.defaultKey);
        assertEquals(Action.WALK_UP, keys.action(Keys.I));
        assertEquals(Action.INVENTORY, keys.action(keys.key(Control.INVENTORY)));
    }

    @Test
    void loadingAValidSwapKeepsItAndAnInvalidFileUsesSafeDefaults() {
        var keys = new KeyBindings();
        keys.load(control -> switch (control) {
            case ATTACK -> Keys.E;
            case INTERACT -> Keys.J;
            default -> control.defaultKey;
        });
        assertEquals(Action.ATTACK, keys.action(Keys.E));
        assertEquals(Action.INTERACT, keys.action(Keys.J));
        keys.load(control -> control == Control.INTERACT ? Keys.H : control.defaultKey);
        assertEquals(Action.INTERACT, keys.action(Keys.E));
        assertEquals(Action.HEAL, keys.action(Keys.H));
    }
}

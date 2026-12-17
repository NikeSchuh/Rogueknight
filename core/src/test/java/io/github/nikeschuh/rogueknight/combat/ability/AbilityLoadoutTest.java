package io.github.nikeschuh.rogueknight.combat.ability;

import com.badlogic.gdx.Input.Keys;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.ui.AbilityLoadoutView;
import io.github.nikeschuh.rogueknight.ui.PauseMenu;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

final class AbilityLoadoutTest {
    private static final ContentId ENTRY = new ContentId("rogueknight:room/ashwick-entry");

    @Test void previousVersionOneSavesDefaultAndOtherRunsNeverShareEdits() {
        var anchor = SaveSlots.newRun(42, ENTRY, 12, 72);
        assertFalse(SaveCodec.encode(anchor).contains("abilityLoadout"));
        var first = new RunProgress(SaveCodec.decode(SaveCodec.encode(anchor)));
        var second = new RunProgress(anchor);
        assertEquals(AbilityLoadout.DEFAULT, first.loadout());
        first.cycleLoadout(0, -1);
        first.cycleLoadout(1, 1);
        assertTrue(first.autosave().pending());
        assertFalse(second.autosave().pending());
        assertEquals(AbilityLoadout.DEFAULT, second.loadout());
        var saved = first.autosaveSnapshot(anchor, 60).stamped(Instant.EPOCH);
        var read = SaveCodec.decode(SaveCodec.encode(saved));
        assertEquals(first.loadout(), new RunProgress(read).loadout());
        assertEquals(Ability.EMPTY, read.loadout().at(0));
        assertEquals(Ability.FLASK, read.loadout().at(1));
        assertEquals(anchor.player(), read.player(), "autosaving an edit keeps the safe checkpoint");
    }

    @Test void malformedLoadoutDoesNotSilentlyChangeAnAssignment() {
        var anchor = SaveSlots.newRun(42, ENTRY, 12, 72);
        var run = new RunProgress(anchor);
        run.cycleLoadout(0, -1);
        String encoded = SaveCodec.encode(run.snapshot(anchor.player(), 10));
        var error = assertThrows(IllegalArgumentException.class,
            () -> SaveCodec.decode(encoded.replace("\"empty\"", "\"rogueknight:ability/unknown\"")));
        assertTrue(error.getMessage().contains("abilityLoadout[0]"));
    }

    @Test void quickKeysRebindAndCannotFireFromTheLoadoutMenu() {
        var input = new ActionInput();
        input.focus(ActionInput.Focus.MENU);
        input.keyDown(Keys.NUM_1);
        assertFalse(input.takePress(Action.QUICK_ONE));
        input.focus(ActionInput.Focus.GAMEPLAY);
        input.keyDown(Keys.NUM_1);
        assertFalse(input.takePress(Action.QUICK_ONE), "opening the game with the menu key held cannot use an ability");
        input.keyUp(Keys.NUM_1);
        input.keyDown(Keys.NUM_1);
        assertTrue(input.takePress(Action.QUICK_ONE));
        assertEquals("", input.bindings().bind(Control.QUICK_TWO, Keys.R));
        input.keyDown(Keys.R);
        assertTrue(input.takePress(Action.QUICK_TWO));
        assertEquals(Action.HEAL, Ability.FLASK.action());
    }

    @Test void loadoutPointerSelectsTheVisibleRowAndBackReturnsToPause() {
        var menu = new PauseMenu();
        menu.enter(PauseMenu.Page.MAIN);
        menu.move(-1);
        assertEquals(5, menu.selected(), "World Map is the last pause row");
        menu.move(-1);
        assertEquals(4, menu.selected(), "Loadout remains just above World Map");
        menu.enter(PauseMenu.Page.LOADOUT);
        assertEquals(0, AbilityLoadoutView.rowAt(960, 540, 300, 200));
        assertEquals(3, AbilityLoadoutView.rowAt(960, 540, 300, 335));
        assertEquals(-1, AbilityLoadoutView.rowAt(960, 540, 40, 200));
        menu.back();
        assertEquals(PauseMenu.Page.MAIN, menu.page());
        assertEquals(4, menu.selected());
    }
}

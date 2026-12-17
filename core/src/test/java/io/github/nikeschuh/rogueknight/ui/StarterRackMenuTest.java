package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.Input;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import io.github.nikeschuh.rogueknight.combat.ability.StarterRack;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.ActionInput.Focus;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class StarterRackMenuTest {
    private static void press(ActionInput input, int key) {
        input.keyDown(key);
        input.keyUp(key);
    }

    private static void click(ActionInput input, int x, int y) {
        input.touchDown(x, y, 0, Input.Buttons.LEFT);
        input.touchUp(x, y, 0, Input.Buttons.LEFT);
    }

    @Test void allFourToolsCanReplaceOnlyTheSelectedSlotAndRepeatedSelectionIsIdempotent() {
        var current = AbilityLoadout.DEFAULT;
        for (var tool : StarterRack.Tool.values()) {
            var next = StarterRack.equip(current, 0, tool);
            assertEquals(tool.ability(), next.at(0));
            assertEquals(Ability.DODGE, next.at(1));
            assertEquals(Ability.FLASK, next.at(2));
            assertSame(next, StarterRack.equip(next, 0, tool));
            current = next;
        }
    }

    @Test void keyboardSwitchesToolsInAFreshRunAndAutosaveReopensTheAssignment() throws Exception {
        var save = SaveSlots.newRun(5, RoomTravel.ENTRY, 70, 70);
        var run = new RunProgress(save);
        var input = new ActionInput();
        input.keyDown(Input.Keys.E);
        input.focus(Focus.MENU);
        input.keyDown(Input.Keys.E);
        var menu = new StarterRackMenu();
        assertEquals(StarterRackMenu.Update.OPEN, menu.update(input, 1280, 720, run.loadout(), run::assignLoadout));
        press(input, Input.Keys.RIGHT);
        press(input, Input.Keys.DOWN);
        assertEquals(StarterRackMenu.Update.OPEN, menu.update(input, 1280, 720, run.loadout(), run::assignLoadout));
        press(input, Input.Keys.ENTER);
        assertEquals(StarterRackMenu.Update.EQUIPPED, menu.update(input, 1280, 720, run.loadout(), run::assignLoadout));
        assertEquals(Ability.LONG_BOW, run.loadout().at(1));
        assertEquals(Ability.SWORD, run.loadout().at(0));
        assertEquals(Ability.FLASK, run.loadout().at(2));
        assertTrue(run.autosave().flush(() -> run.autosaveSnapshot(save, 30), snapshot -> {
            var reopened = new RunProgress(SaveCodec.decode(SaveCodec.encode(snapshot)));
            assertEquals(run.loadout(), reopened.loadout());
            assertEquals(save.equipment(), reopened.equipment());
        }));
        assertEquals(AbilityLoadout.DEFAULT, SaveSlots.newRun(6, RoomTravel.ENTRY, 70, 70).loadout());
    }

    @Test void pointerSelectionCannotAttackAndEscapeCannotEquip() {
        var input = new ActionInput();
        input.focus(Focus.MENU);
        var menu = new StarterRackMenu();
        click(input, 760, 266); // Third slot.
        assertEquals(StarterRackMenu.Update.OPEN, menu.update(input, 1280, 720, AbilityLoadout.DEFAULT, failWrite()));
        input.touchDown(430, 415, 0, Input.Buttons.LEFT); // Spring Kit, held across focus change.
        assertEquals(StarterRackMenu.Update.EQUIPPED, menu.update(input, 1280, 720, AbilityLoadout.DEFAULT,
            result -> assertEquals(Ability.SPRING_SNARE, result.at(2))));
        input.focus(Focus.GAMEPLAY);
        input.touchDown(430, 415, 0, Input.Buttons.LEFT);
        assertFalse(input.takePress(Action.ATTACK));
        input.touchUp(430, 415, 0, Input.Buttons.LEFT);

        input.focus(Focus.MENU);
        press(input, Input.Keys.ESCAPE);
        assertEquals(StarterRackMenu.Update.CANCELLED, new StarterRackMenu().update(input, 1280, 720,
            AbilityLoadout.DEFAULT, failWrite()));
    }

    private static java.util.function.Consumer<AbilityLoadout> failWrite() {
        return ignored -> fail("Must not equip without confirmation");
    }
}

package io.github.nikeschuh.rogueknight.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PauseMenuTest {
    @Test
    void bothTravelAndQuitDefaultToCancelAndBackDoesNotUnpause() {
        var menu = new PauseMenu();
        assertFalse(menu.open());
        menu.enter(PauseMenu.Page.MAIN);
        menu.enter(PauseMenu.Page.RETURN_TO_SHRINE);
        assertEquals(0, menu.selected());
        assertTrue(menu.confirmation());
        menu.move(1);
        assertEquals(1, menu.selected());
        menu.back();
        assertEquals(PauseMenu.Page.MAIN, menu.page());
        assertTrue(menu.open());
        assertEquals(2, menu.selected());
        menu.enter(PauseMenu.Page.SAVE_AND_QUIT);
        assertEquals(0, menu.selected());
        assertEquals(0, PauseMenuView.rowAt(960, 540, 300, 290, menu));
        assertEquals(1, PauseMenuView.rowAt(960, 540, 300, 337, menu));
        assertEquals(-1, PauseMenuView.rowAt(960, 540, 200, 337, menu));
        menu.back();
        assertEquals(3, menu.selected());
        menu.back();
        assertFalse(menu.open());
    }
}

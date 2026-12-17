package io.github.nikeschuh.rogueknight.ui;

import io.github.nikeschuh.rogueknight.save.SaveNotice;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TitleMenuTest {
    @TempDir Path temp;

    @Test
    void continuePicksNewestUsableSaveAndCannotPickEmptyBlockedOrIncompatibleSlots() {
        var old = new SaveSlots.Summary(1, RoomTravel.ENTRY, 0, Instant.ofEpochSecond(50), SaveNotice.EMPTY);
        var recent = new SaveSlots.Summary(2, RoomTravel.COURTYARD, 60, Instant.ofEpochSecond(100), SaveNotice.EMPTY);
        var blocked = new SaveSlots.Summary(3, RoomTravel.ENTRY, 60, Instant.ofEpochSecond(120), SaveNotice.UNAVAILABLE_LOCATION);
        var empty = new SaveSlots.Summary(1, null, -1, null, SaveNotice.EMPTY);
        assertEquals(2, TitleMenu.continueSlot(List.of(old, blocked, recent)).orElseThrow());
        assertTrue(TitleMenu.continueSlot(List.of(empty, blocked)).isEmpty());
        assertTrue(TitleMenu.canCreate(empty));
        assertFalse(TitleMenu.canCreate(blocked));
        assertFalse(TitleMenu.canLoad(empty));
    }

    @Test
    void newGameCannotOverwriteAnExistingRunEvenIfTheSlotChangedAfterListing() throws IOException {
        var path = temp.resolve("slot.json");
        var saves = new SaveSlots(path, Clock.systemUTC());
        var first = SaveSlots.newRun(1, RoomTravel.ENTRY, 224, 64);
        var other = SaveSlots.newRun(2, RoomTravel.ENTRY, 224, 64);
        saves.createNew(1, first);
        var original = Files.readString(path);
        assertThrows(IOException.class, () -> saves.createNew(1, other));
        assertEquals(original, Files.readString(path));
        assertFalse(TitleMenu.canLoad(saves.list(player -> false).get(0)));
        assertFalse(TitleMenu.canCreate(saves.list(player -> false).get(0)));
    }

    @Test
    void submenuReturnsToItsMainItemAndPointerHitsOnlyTheRow() {
        var title = new TitleMenu();
        title.open(TitleMenu.Page.OPTIONS, 2);
        title.back();
        assertEquals(TitleMenu.Page.MAIN, title.page());
        assertEquals(TitleMenu.Command.OPTIONS.ordinal(), title.selected());
        title.move(1);
        assertEquals(TitleMenu.Command.QUIT.ordinal(), title.selected());
        assertEquals(1, TitleMenuView.rowAt(960, 400, 192, 5));
        assertEquals(-1, TitleMenuView.rowAt(960, 400, 175, 5));
        assertEquals(0, SaveSlotMenu.rowAt(960, 400, 112));
    }
}

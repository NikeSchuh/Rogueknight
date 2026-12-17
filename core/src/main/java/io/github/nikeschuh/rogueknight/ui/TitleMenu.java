package io.github.nikeschuh.rogueknight.ui;

import io.github.nikeschuh.rogueknight.save.SaveSlots;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;

public final class TitleMenu {
    public enum Page { MAIN, NEW_GAME, LOAD_GAME, OPTIONS, AUDIO, DISPLAY, CONTROLS, ACCESSIBILITY }
    public enum Command {
        NEW_GAME("New Game"), CONTINUE("Continue"), LOAD_GAME("Load Game"), OPTIONS("Options"), QUIT("Quit");

        public final String label;
        Command(String label) { this.label = label; }
    }

    public enum SlotAction {
        OVERWRITE("Overwrite"), DELETE("Delete");
        public final String label;
        SlotAction(String label) { this.label = label; }
    }

    public record Confirmation(SlotAction action, int slot, boolean destructiveSelected) {}

    private Page page = Page.MAIN;
    private Confirmation confirmation;
    private int selected;

    public Page page() { return page; }
    public int selected() { return selected; }
    public void select(int row) { selected = row; }
    public void open(Page page, int row) { this.page = page; confirmation = null; select(row); }

    public Confirmation confirmation() { return confirmation; }
    public void confirm(SlotAction action, int slot) { confirmation = new Confirmation(action, slot, false); }
    public void chooseConfirmation(boolean destructive) {
        if (confirmation != null) confirmation = new Confirmation(confirmation.action(), confirmation.slot(), destructive);
    }
    public void cancelConfirmation() { confirmation = null; }

    public int rowCount() {
        return switch (page) {
            case MAIN -> Command.values().length;
            case NEW_GAME, LOAD_GAME -> 3;
            case OPTIONS -> 7;
            case AUDIO, DISPLAY, CONTROLS, ACCESSIBILITY -> 0;
        };
    }

    public void move(int direction) { selected = Math.floorMod(selected + direction, rowCount()); }

    public void back() {
        if (page == Page.AUDIO || page == Page.DISPLAY || page == Page.CONTROLS || page == Page.ACCESSIBILITY) {
            open(Page.OPTIONS, page == Page.AUDIO ? 2 : page == Page.DISPLAY ? 3 : page == Page.CONTROLS ? 4 : 5); return;
        }
        open(Page.MAIN, switch (page) {
            case NEW_GAME -> Command.NEW_GAME.ordinal();
            case LOAD_GAME -> Command.LOAD_GAME.ordinal();
            case OPTIONS -> Command.OPTIONS.ordinal();
            case MAIN, AUDIO, DISPLAY, CONTROLS, ACCESSIBILITY -> selected;
        });
    }

    public void home(List<SaveSlots.Summary> slots) {
        open(Page.MAIN, (continueSlot(slots).isPresent() ? Command.CONTINUE : Command.NEW_GAME).ordinal());
    }

    public static boolean canCreate(SaveSlots.Summary slot) { return !slot.occupied(); }
    public static boolean canLoad(SaveSlots.Summary slot) {
        return slot.room() != null && !slot.notice().blocksPlay();
    }

    public static OptionalInt continueSlot(List<SaveSlots.Summary> slots) {
        return slots.stream().filter(TitleMenu::canLoad)
            .max(Comparator.comparing(SaveSlots.Summary::savedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(slot -> -slot.number()))
            .map(slot -> OptionalInt.of(slot.number())).orElseGet(OptionalInt::empty);
    }
}

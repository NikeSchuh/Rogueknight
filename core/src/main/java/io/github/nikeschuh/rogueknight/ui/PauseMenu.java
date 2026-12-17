package io.github.nikeschuh.rogueknight.ui;

public final class PauseMenu {
    public enum Page {
        CLOSED(0), MAIN(5), OPTIONS(7), AUDIO(0), DISPLAY(0), CONTROLS(0), ACCESSIBILITY(0), LOADOUT(4), RETURN_TO_SHRINE(2), SAVE_AND_QUIT(2);
        final int rows;
        Page(int rows) { this.rows = rows; }
    }

    private Page page = Page.CLOSED;
    private int selected;

    public boolean open() { return page != Page.CLOSED; }
    public Page page() { return page; }
    public int selected() { return selected; }
    public int rows() { return page.rows; }

    public void enter(Page next) { page = next; selected = 0; }
    public void select(int row) { selected = row; }
    public void move(int direction) { selected = Math.floorMod(selected + direction, rows()); }

    public void back() {
        if (page == Page.AUDIO || page == Page.DISPLAY || page == Page.CONTROLS || page == Page.ACCESSIBILITY) {
            int option = page == Page.AUDIO ? 2 : page == Page.DISPLAY ? 3 : page == Page.CONTROLS ? 4 : 5;
            enter(Page.OPTIONS); select(option); return;
        }
        int previous = switch (page) {
            case OPTIONS -> 1;
            case RETURN_TO_SHRINE -> 2;
            case SAVE_AND_QUIT -> 3;
            case LOADOUT -> 4;
            default -> -1;
        };
        if (previous < 0) enter(Page.CLOSED);
        else {
            enter(Page.MAIN);
            select(previous);
        }
    }

    public boolean confirmation() { return page == Page.RETURN_TO_SHRINE || page == Page.SAVE_AND_QUIT; }
}

package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.story.StoryObjectives;
import io.github.nikeschuh.rogueknight.knowledge.FieldJournal.Entry;

import java.util.List;
import java.util.function.Consumer;

/** Modal two-column journal. Merely opening or moving the selection does not mark notes read. */
public final class FieldJournalView {
    private static final int ROW = 38;
    private static final int HEADER = 103;
    private static final int FOOTER = 55;
    private int selected;
    private boolean reading;
    private int sourcePage;
    private boolean objectives;

    private record Layout(int left, int top, int width, int height, int indexWidth, int rows) {
        Layout(int screenWidth, int screenHeight) {
            this((screenWidth - Math.min(800, screenWidth - 32)) / 2,
                (screenHeight + Math.min(540, screenHeight - 28)) / 2, Math.min(800, screenWidth - 32),
                Math.min(540, screenHeight - 28), Math.min(264, (screenWidth - 32) / 3),
                Math.max(1, (Math.min(540, screenHeight - 28) - HEADER - FOOTER) / ROW));
        }
    }

    public void reset() {
        selected = 0;
        objectives = false;
        reading = false;
        sourcePage = 0;
    }

    public boolean update(ActionInput input, List<Entry> entries, int width, int height, Consumer<Entry> openEntry) {
        if (input.takeMenuBack() || input.takePress(Action.JOURNAL)) return false;
        var click = input.takeMenuClick().orElse(null);
        var box = new Layout(width, height);
        if (click != null && click.screenX() >= box.left + box.width - 92 && click.screenX() < box.left + box.width - 16
            && click.screenY() >= height - box.top + 17 && click.screenY() < height - box.top + 55) return false;
        if (input.takePress(Action.JOURNAL_TAB) || (click != null
            && click.screenX() >= box.left + box.width - 236 && click.screenX() < box.left + box.width - 102
            && click.screenY() >= height - box.top + 17 && click.screenY() < height - box.top + 55)) {
            objectives = !objectives;
            input.suppressUntilRelease();
            return true;
        }
        if (objectives || entries.isEmpty()) return true;
        selected = Math.min(selected, entries.size() - 1);
        int delta = (input.takePress(Action.WALK_DOWN) ? 1 : 0) - (input.takePress(Action.WALK_UP) ? 1 : 0);
        if (delta != 0) {
            selected = Math.floorMod(selected + delta, entries.size());
            reading = false;
            sourcePage = 0;
        }
        boolean open = input.takePress(Action.CONFIRM);
        if (click != null) {
            int y = click.screenY() - (height - box.top) - HEADER;
            if (click.screenX() >= box.left + 18 && click.screenX() < box.left + 18 + box.indexWidth
                && y >= 0 && y / ROW < box.rows) {
                int row = first(box) + y / ROW;
                if (row < entries.size()) {
                    selected = row;
                    sourcePage = 0;
                    open = true;
                }
            }
        }
        var entry = entries.get(selected);
        int step = (input.takePress(Action.WALK_RIGHT) ? 1 : 0) - (input.takePress(Action.WALK_LEFT) ? 1 : 0);
        if (open) {
            reading = true;
            openEntry.accept(entry);
        }
        sourcePage = Math.max(0, Math.min(Math.max(0, entry.sources().size() - 1), sourcePage + step));
        return true;
    }

    private int first(Layout box) { return selected / box.rows * box.rows; }

    public void draw(SpriteBatch batch, Skin skin, int width, int height, List<Entry> entries, StoryObjectives.View goals, int seals, int regions, String key) {
        var box = new Layout(width, height);
        var scrim = skin.getDrawable("menu-scrim");
        scrim.draw(batch, 0, 0, width, height);
        scrim.draw(batch, box.left, box.top - box.height, box.width, box.height);
        var text = skin.getFont("small");
        var headline = skin.getFont("value");
        var ivory = skin.getColor("ivory");
        text.setColor(ivory);
        headline.setColor(ivory);
        int left = box.left + 18;
        headline.draw(batch, "Field Journal", left, box.top - 20);
        drawLine(batch, text, entries.size() + " entries  |  " + entries.stream().filter(Entry::unread).count() + " unread"
            + "  |  Witness seals: " + seals + " / " + regions,
            left, box.top - 65, box.width - 36);
        skin.getDrawable("panel").draw(batch, box.left + box.width - 92, box.top - 55, 76, 38);
        text.draw(batch, "Close", box.left + box.width - 92, box.top - 28, 76, Align.center, false);
        int tab = box.left + box.width - 236;
        skin.getDrawable(objectives ? "hover" : "panel").draw(batch, tab, box.top - 55, 134, 38);
        text.draw(batch, objectives ? "Notes (Tab)" : "Objectives (Tab)", tab, box.top - 28, 134, Align.center, false);
        if (objectives) {
            ObjectiveTrackerView.draw(batch, skin, left, box.top - HEADER, box.width - 36, goals);
        } else if (entries.isEmpty()) {
            drawLine(batch, text, "Nothing recorded yet. Read clues and look for foes.", left, box.top - HEADER, box.width - 36);
        } else {
            for (int i = first(box); i < Math.min(entries.size(), first(box) + box.rows); i++) {
                int y = box.top - HEADER - (i - first(box) + 1) * ROW;
                var entry = entries.get(i);
                skin.getDrawable(i == selected ? "hover" : "panel").draw(batch, left, y + 3, box.indexWidth, ROW - 3);
                if (entry.unread()) text.setColor(1f, .78f, .43f, 1f);
                drawLine(batch, text, (entry.unread() ? "* " : "") + entry.title(), left + 10, y + 28, box.indexWidth - 20);
                text.setColor(ivory);
            }
            int x = left + box.indexWidth + 18;
            int w = box.width - box.indexWidth - 54;
            var entry = entries.get(Math.min(selected, entries.size() - 1));
            int y = box.top - HEADER;
            drawLine(batch, text, entry.category().toUpperCase(java.util.Locale.ROOT), x, y, w);
            y -= 30;
            if (reading) {
                drawLine(batch, headline, entry.title(), x, y, w);
                y -= Math.ceil(headline.getLineHeight()) + 10;
                y = paragraph(batch, text, entry.observation(), x, y, w) - 12;
                if (!entry.interpretation().isEmpty()) {
                    y = paragraph(batch, text, "Interpretation: " + entry.interpretation(), x, y, w) - 12;
                }
                int page = Math.min(sourcePage, entry.sources().size() - 1);
                int foot = box.top - box.height + FOOTER + 24;
                y = Math.max(y, foot);
                text.setColor(1f, .78f, .43f, 1f);
                drawLine(batch, text, page < 0 ? "Source location" :
                    "Source " + (page + 1) + "/" + entry.sources().size(), x, y, w);
                text.setColor(ivory);
                drawLine(batch, text, page < 0 ? "Not recorded in this save" : entry.sources().get(page), x, y - 25, w);
            } else {
                drawLine(batch, text, "Open an entry to read it.", x, y, w);
            }
        }
        drawLine(batch, text, objectives ? "Tab: Notes   |   " + key + "/Esc: Close"
            : "Up/Down: Browse   |   Enter: Read   |   Left/Right: Sources   |   " + key + "/Esc: Close",
            left, box.top - box.height + 35, box.width - 36);
        text.setColor(1, 1, 1, 1);
        headline.setColor(1, 1, 1, 1);
    }

    private static int paragraph(SpriteBatch batch, com.badlogic.gdx.graphics.g2d.BitmapFont font, String line,
                                 int x, int y, int width) {
        return y - (int) Math.ceil(font.draw(batch, line, x, y, width, Align.left, true).height);
    }

    private static void drawLine(SpriteBatch batch, com.badlogic.gdx.graphics.g2d.BitmapFont font, String line,
                                 int x, int y, int width) {
        var layout = new GlyphLayout();
        layout.setText(font, line, 0, line.length(), font.getColor(), width, Align.left, false, "...");
        font.draw(batch, layout, x, y);
    }
}

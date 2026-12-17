package io.github.nikeschuh.rogueknight.equipment.inventory;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;

/** A modal eight-slot bag. Confirm a source, then confirm a destination to move or swap. */
public final class InventoryPanel {
    private static final int COLUMNS = 2;
    private static final int MARGIN = 16;
    private static final int ROW_TOP = 53;
    private static final int GAP = 5;

    public enum Result { OPEN, CHANGED, BLOCKED, CLOSE }

    private int selected;
    private int source = -1;
    private String status = "Choose an item to move it.";

    private record Layout(int left, int top, int width, int height, int cellWidth, int rowHeight) {
        static Layout of(int width, int height) {
            int w = Math.min(484, Math.max(100, width - MARGIN * 2));
            int h = Math.min(335, Math.max(168, height - MARGIN * 2));
            return new Layout((width - w) / 2, (height + h) / 2, w, h,
                (w - MARGIN * 2 + GAP) / COLUMNS, (h - ROW_TOP - 79) / (Inventory.CAPACITY / COLUMNS));
        }
    }

    public Result update(ActionInput input, int width, int height, Inventory bag, Inventory.Placement location) {
        if (!input.active() || input.focus() != ActionInput.Focus.INVENTORY) return Result.OPEN;
        if (input.takeMenuBack() || input.takePress(Action.INVENTORY)) return Result.CLOSE;
        if (input.takePress(Action.WALK_LEFT)) selected = Math.floorMod(selected - 1, Inventory.CAPACITY);
        if (input.takePress(Action.WALK_RIGHT)) selected = (selected + 1) % Inventory.CAPACITY;
        if (input.takePress(Action.WALK_UP)) selected = Math.floorMod(selected - COLUMNS, Inventory.CAPACITY);
        if (input.takePress(Action.WALK_DOWN)) selected = (selected + COLUMNS) % Inventory.CAPACITY;
        if (input.takePress(Action.DELETE_SLOT)) return drop(bag, location);
        var pointer = input.takeMenuClick().orElse(null);
        if (pointer != null) {
            var layout = Layout.of(width, height);
            int x = pointer.screenX() - layout.left() - MARGIN;
            int y = pointer.screenY() - (height - layout.top());
            if (y >= layout.height() - 34 && y < layout.height() - 8 && x >= 0
                && x < layout.width() - MARGIN * 2) {
                if (x >= layout.cellWidth()) return Result.CLOSE;
                return drop(bag, location);
            }
            int dy = y - ROW_TOP;
            if (x < 0 || dy < 0 || layout.rowHeight() <= GAP || x / layout.cellWidth() >= COLUMNS
                || dy / layout.rowHeight() >= Inventory.CAPACITY / COLUMNS
                || x % layout.cellWidth() >= layout.cellWidth() - GAP
                || dy % layout.rowHeight() >= layout.rowHeight() - GAP) return Result.OPEN;
            selected = (dy / layout.rowHeight()) * COLUMNS + x / layout.cellWidth();
        } else if (!input.takePress(Action.CONFIRM)) return Result.OPEN;

        if (source < 0) {
            if (bag.at(selected).isEmpty()) return Result.OPEN;
            source = selected;
            status = "Choose a destination to move or swap.";
            return Result.OPEN;
        }
        boolean moved = bag.moveOrSwap(source, selected);
        status = moved ? "Bag updated." : "Move cancelled.";
        source = -1;
        return moved ? Result.CHANGED : Result.OPEN;
    }

    private Result drop(Inventory bag, Inventory.Placement location) {
        int slot = source < 0 ? selected : source;
        if (bag.at(slot).isEmpty()) return Result.OPEN;
        if (!bag.drop(slot, location)) {
            status = "No room for another ground item.";
            return Result.BLOCKED;
        }
        selected = slot;
        source = -1;
        status = "Dropped beside Rowan.";
        return Result.CHANGED;
    }

    public void draw(SpriteBatch batch, Skin skin, Texture pixel, int width, int height, Inventory bag) {
        var layout = Layout.of(width, height);
        int x0 = layout.left() + MARGIN;
        int content = layout.width() - MARGIN * 2;
        batch.setColor(0, 0, 0, .56f);
        batch.draw(pixel, 0, 0, width, height);
        batch.setColor(1, 1, 1, 1);
        skin.getDrawable("menu-scrim").draw(batch, layout.left(), layout.top() - layout.height(),
            layout.width(), layout.height());
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        name(batch, title, "Inventory  " + bag.occupied() + "/" + Inventory.CAPACITY, x0, layout.top() - 13, content);
        for (int i = 0; i < Inventory.CAPACITY; i++) {
            int x = x0 + (i % COLUMNS) * layout.cellWidth();
            int y = layout.top() - ROW_TOP - (i / COLUMNS) * layout.rowHeight();
            int cellHeight = layout.rowHeight() - GAP;
            skin.getDrawable(i == selected || i == source ? "hover" : "panel")
                .draw(batch, x, y - cellHeight, layout.cellWidth() - GAP, cellHeight);
            var item = bag.at(i).orElse(null);
            var label = (i == source ? "> " : "") + (i + 1) + ". " + (item == null ? "Empty" : item.properties().name());
            name(batch, font, label, x + 7, y - 5, layout.cellWidth() - 16);
        }
        int bottom = layout.top() - layout.height();
        name(batch, font, status, x0, bottom + 69, content);
        name(batch, font, "Arrows: choose   Enter: move   Delete: drop", x0, bottom + 50, content);
        skin.getDrawable("panel").draw(batch, x0, bottom + 8, layout.cellWidth() - GAP, 26);
        skin.getDrawable("panel").draw(batch, x0 + layout.cellWidth(), bottom + 8, layout.cellWidth() - GAP, 26);
        name(batch, font, "Drop item", x0 + 8, bottom + 30, layout.cellWidth() - 18);
        name(batch, font, "Close (Esc)", x0 + layout.cellWidth() + 8, bottom + 30, layout.cellWidth() - 18);
        title.setColor(1, 1, 1, 1);
        font.setColor(1, 1, 1, 1);
    }

    private static void name(SpriteBatch batch, BitmapFont font, String text, int x, int y, int width) {
        if (width > 0) font.draw(batch, text, x, y, 0, text.length(), width, Align.left, false, "...");
    }
}

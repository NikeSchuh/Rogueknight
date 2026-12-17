package io.github.nikeschuh.rogueknight.equipment.inventory;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import io.github.nikeschuh.rogueknight.assets.ArmorIcons;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentLoadout.Baseline;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentSlot;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;

/** A modal bag and equipment panel. Choose a source, then confirm a destination. */
public final class InventoryPanel {
    private static final EquipmentSlot[] GEAR = EquipmentSlot.values();
    private static final int COLUMNS = 2;
    private static final int MARGIN = 16;
    private static final int ROW_TOP = 53;
    private static final int GAP = 5;

    public enum Result { OPEN, CHANGED, BLOCKED, CLOSE }

    private boolean gear;
    private int gearSelection;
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

    public Result update(ActionInput input, int width, int height, Inventory bag, Inventory.Placement location,
                         Values intrinsic) {
        return update(input, width, height, bag, location, new Baseline(intrinsic));
    }

    public Result update(ActionInput input, int width, int height, Inventory bag, Inventory.Placement location,
                         Baseline attributes) {
        if (!input.active() || input.focus() != ActionInput.Focus.INVENTORY) return Result.OPEN;
        if (input.takeMenuBack() || input.takePress(Action.INVENTORY)) return Result.CLOSE;
        if (input.takePress(Action.INVENTORY_TAB)) {
            toggleGear();
            return Result.OPEN;
        }
        if (input.takePress(Action.WALK_LEFT)) step(-1);
        if (input.takePress(Action.WALK_RIGHT)) step(1);
        if (input.takePress(Action.WALK_UP)) step(-COLUMNS);
        if (input.takePress(Action.WALK_DOWN)) step(COLUMNS);
        if (input.takePress(Action.DELETE_SLOT)) return gear ? takeOff(bag, attributes) : drop(bag, location);
        var pointer = input.takeMenuClick().orElse(null);
        if (pointer != null) {
            var layout = Layout.of(width, height);
            int x = pointer.screenX() - layout.left() - MARGIN;
            int y = pointer.screenY() - (height - layout.top());
            if (x >= layout.cellWidth() && x < layout.width() - MARGIN * 2 && y >= 8 && y < 38) {
                toggleGear();
                return Result.OPEN;
            }
            if (y >= layout.height() - 34 && y < layout.height() - 8 && x >= 0
                && x < layout.width() - MARGIN * 2) {
                if (x >= layout.cellWidth()) return Result.CLOSE;
                return gear ? takeOff(bag, attributes) : drop(bag, location);
            }
            int dy = y - ROW_TOP;
            if (x < 0 || dy < 0 || layout.rowHeight() <= GAP || x / layout.cellWidth() >= COLUMNS
                || dy / layout.rowHeight() >= Inventory.CAPACITY / COLUMNS
                || x % layout.cellWidth() >= layout.cellWidth() - GAP
                || dy % layout.rowHeight() >= layout.rowHeight() - GAP) return Result.OPEN;
            int index = (dy / layout.rowHeight()) * COLUMNS + x / layout.cellWidth();
            if (gear && index >= GEAR.length) return Result.OPEN;
            if (gear) gearSelection = index;
            else selected = index;
        } else if (!input.takePress(Action.CONFIRM)) return Result.OPEN;

        if (gear) return source < 0 ? takeOff(bag, attributes) : equip(bag, attributes);
        if (source < 0) {
            if (bag.at(selected).isEmpty()) return Result.OPEN;
            source = selected;
            status = "Choose a bag slot, or switch to Equipment.";
            return Result.OPEN;
        }
        boolean moved = bag.moveOrSwap(source, selected);
        status = moved ? "Bag updated." : "Move cancelled.";
        source = -1;
        return moved ? Result.CHANGED : Result.OPEN;
    }

    private void toggleGear() {
        gear = !gear;
        if (gear) status = source < 0 ? "Choose a slot to take gear off." : "Choose where to equip the bag item.";
        else status = source < 0 ? "Choose an item to move it." : "Choose a bag slot, or switch to Equipment.";
    }

    private void step(int delta) {
        if (gear) gearSelection = Math.floorMod(gearSelection + delta, GEAR.length);
        else selected = Math.floorMod(selected + delta, Inventory.CAPACITY);
    }

    private Result equip(Inventory bag, Baseline attributes) {
        var slot = GEAR[gearSelection];
        var result = bag.equip(source, slot, attributes);
        return switch (result) {
            case MOVED -> {
                source = -1;
                status = "Equipped to " + slot.label() + ".";
                yield Result.CHANGED;
            }
            case INVALID_CATEGORY -> {
                status = "That item does not fit " + slot.label() + ".";
                yield Result.BLOCKED;
            }
            case REQUIREMENTS -> {
                status = "Rowan does not meet the item requirements.";
                yield Result.BLOCKED;
            }
            case DEPENDENT_REQUIREMENTS -> {
                status = "Other gear needs these stat bonuses.";
                yield Result.BLOCKED;
            }
            default -> {
                source = -1;
                status = "That bag slot is empty.";
                yield Result.OPEN;
            }
        };
    }

    private Result takeOff(Inventory bag, Baseline attributes) {
        return switch (bag.unequip(GEAR[gearSelection], attributes)) {
            case MOVED -> {
                status = "Returned to the bag.";
                yield Result.CHANGED;
            }
            case FULL -> {
                status = "Bag full. Item remains equipped.";
                yield Result.BLOCKED;
            }
            case DEPENDENT_REQUIREMENTS -> {
                status = "Other gear needs these stat bonuses.";
                yield Result.BLOCKED;
            }
            default -> Result.OPEN;
        };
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
        name(batch, title, gear ? "Equipment" : "Inventory  " + bag.occupied() + "/" + Inventory.CAPACITY,
            x0, layout.top() - 13, layout.cellWidth() - GAP);
        int right = x0 + layout.cellWidth();
        skin.getDrawable("panel").draw(batch, right, layout.top() - 38, layout.cellWidth() - GAP, 30);
        name(batch, font, gear ? "Bag (Tab)" : "Equipment (Tab)", right + 8, layout.top() - 14, layout.cellWidth() - 18);
        for (int i = 0; i < (gear ? GEAR.length : Inventory.CAPACITY); i++) {
            int x = x0 + (i % COLUMNS) * layout.cellWidth();
            int y = layout.top() - ROW_TOP - (i / COLUMNS) * layout.rowHeight();
            int cellHeight = layout.rowHeight() - GAP;
            boolean highlighted = gear ? i == gearSelection : i == selected || i == source;
            skin.getDrawable(highlighted ? "hover" : "panel")
                .draw(batch, x, y - cellHeight, layout.cellWidth() - GAP, cellHeight);
            var item = (gear ? bag.equippedAt(GEAR[i]) : bag.at(i)).orElse(null);
            var itemName = item == null ? "Empty" : item.properties().name();
            String icon = item == null && gear ? ArmorIcons.emptySlot(GEAR[i].category()) : ArmorIcons.forItem(item);
            int labelWidth = layout.cellWidth() - 16;
            if (icon != null && skin.has(icon, Drawable.class)) {
                float previous = batch.getPackedColor();
                if (item == null) batch.setColor(1f, 1f, 1f, .32f);
                skin.getDrawable(icon).draw(batch, x + layout.cellWidth() - 27,
                    y - (cellHeight + ArmorIcons.SIZE) / 2, ArmorIcons.SIZE, ArmorIcons.SIZE);
                batch.setPackedColor(previous);
                labelWidth -= 22;
            }
            if (gear) {
                name(batch, font, GEAR[i].label(), x + 7, y - 5, labelWidth);
                if (cellHeight >= 35) name(batch, font, itemName, x + 7, y - 22, labelWidth);
            } else {
                var label = (i == source ? "> " : "") + (i + 1) + ". " + itemName;
                name(batch, font, label, x + 7, y - 5, labelWidth);
            }
        }
        int bottom = layout.top() - layout.height();
        name(batch, font, status, x0, bottom + 69, content);
        var shortcuts = gear
            ? (source >= 0 ? "Enter: equip   Tab: bag" : "Enter: take off   Tab: bag")
            : "Enter: select/move   Tab: gear   Delete: drop";
        name(batch, font, shortcuts, x0, bottom + 50, content);
        skin.getDrawable("panel").draw(batch, x0, bottom + 8, layout.cellWidth() - GAP, 26);
        skin.getDrawable("panel").draw(batch, x0 + layout.cellWidth(), bottom + 8, layout.cellWidth() - GAP, 26);
        name(batch, font, gear ? "Take off" : "Drop item", x0 + 8, bottom + 30, layout.cellWidth() - 18);
        name(batch, font, "Close (Esc)", x0 + layout.cellWidth() + 8, bottom + 30, layout.cellWidth() - 18);
        title.setColor(1, 1, 1, 1);
        font.setColor(1, 1, 1, 1);
    }

    private static void name(SpriteBatch batch, BitmapFont font, String text, int x, int y, int width) {
        if (width > 0) font.draw(batch, text, x, y, 0, text.length(), width, Align.left, false, "...");
    }
}

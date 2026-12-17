package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.assets.AbilityIcons;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.combat.ability.StarterRack;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.ActionInput.Focus;
import io.github.nikeschuh.rogueknight.input.KeyBindings;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.function.Consumer;

/** Modal two-axis chooser: select a quick slot, then equip one of four loaner tools. */
public final class StarterRackMenu {
    private static final StarterRack.Tool[] TOOLS = StarterRack.Tool.values();
    private static final int PANEL_WIDTH = 472;
    private static final int PANEL_HEIGHT = 330;
    private static final int MARGIN = 20;
    private static final int SLOT_TOP = 56;
    private static final int SLOT_HEIGHT = 31;
    private static final int ROW_TOP = 100;
    private static final int ROW_HEIGHT = 37;
    private static final int ROW_GAP = 3;
    private static final int CLOSE = TOOLS.length;

    public enum Update { OPEN, EQUIPPED, CANCELLED }

    private int selected;
    private int slot;

    public Update update(ActionInput input, int width, int height, AbilityLoadout loadout,
                         Consumer<AbilityLoadout> equip) {
        if (!input.active() || input.focus() != Focus.MENU) return Update.OPEN;
        if (input.takeMenuBack()) return Update.CANCELLED;
        if (input.takePress(Action.WALK_UP)) selected = Math.floorMod(selected - 1, CLOSE + 1);
        if (input.takePress(Action.WALK_DOWN)) selected = (selected + 1) % (CLOSE + 1);
        if (input.takePress(Action.WALK_LEFT)) slot = Math.floorMod(slot - 1, AbilityLoadout.SIZE);
        if (input.takePress(Action.WALK_RIGHT)) slot = (slot + 1) % AbilityLoadout.SIZE;
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int x = aim.screenX() - left(width) - MARGIN;
            int y = aim.screenY() - (height - PANEL_HEIGHT) / 2;
            if (x < 0 || x >= contentWidth(width)) return Update.OPEN;
            if (y >= SLOT_TOP && y < SLOT_TOP + SLOT_HEIGHT) {
                slot = Math.min(AbilityLoadout.SIZE - 1, x / slotWidth(width));
                return Update.OPEN;
            }
            int dy = y - ROW_TOP;
            if (dy < 0 || dy / ROW_HEIGHT > CLOSE || dy % ROW_HEIGHT >= ROW_HEIGHT - ROW_GAP) return Update.OPEN;
            selected = dy / ROW_HEIGHT;
        } else if (!input.takePress(Action.CONFIRM)) return Update.OPEN;
        if (selected == CLOSE) return Update.CANCELLED;
        equip.accept(StarterRack.equip(loadout, slot, TOOLS[selected]));
        return Update.EQUIPPED;
    }

    private static int panelWidth(int width) { return Math.min(PANEL_WIDTH, Math.max(width, 3 * MARGIN)); }
    private static int left(int width) { return (width - panelWidth(width)) / 2; }
    private static int contentWidth(int width) { return panelWidth(width) - 2 * MARGIN; }
    private static int slotWidth(int width) { return contentWidth(width) / AbilityLoadout.SIZE; }

    public void draw(SpriteBatch batch, Skin skin, Texture pixel, int width, int height,
                     AbilityLoadout loadout, KeyBindings keys, AbilityIcons icons) {
        batch.setColor(0, 0, 0, .54f);
        batch.draw(pixel, 0, 0, width, height);
        batch.setColor(1, 1, 1, 1);
        int panelLeft = left(width);
        int top = (height + PANEL_HEIGHT) / 2;
        int x = panelLeft + MARGIN;
        int content = contentWidth(width);
        skin.getDrawable("menu-scrim").draw(batch, panelLeft, top - PANEL_HEIGHT, panelWidth(width), PANEL_HEIGHT);
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        title.draw(batch, "Courtyard Practice Rack", x, top - 19);
        int cell = slotWidth(width);
        for (int i = 0; i < AbilityLoadout.SIZE; i++) {
            int left = x + i * cell;
            int y = top - SLOT_TOP;
            var equipped = loadout.at(i);
            skin.getDrawable(i == slot ? "hover" : "panel").draw(batch, left, y - SLOT_HEIGHT, cell - 3, SLOT_HEIGHT);
            icons.draw(batch, equipped, left + 6, y - 23);
            String shortName = switch (equipped) {
                case SWORD -> "Sword";
                case DODGE -> "Dodge";
                case FLASK -> "Flask";
                case LONG_BOW -> "Longbow";
                case SACRED_BOLT -> "Bolt";
                case SPRING_SNARE -> "Snare";
                case EMPTY -> "Empty";
            };
            String label = "[" + keys.label(AbilityLoadout.QUICK_KEYS.get(i)) + "] " + shortName;
            truncate(font, batch, label, left + 28, y - 7, cell - 34);
        }
        for (int i = 0; i <= CLOSE; i++) {
            int y = top - ROW_TOP - i * ROW_HEIGHT;
            int button = ROW_HEIGHT - ROW_GAP;
            skin.getDrawable(i == selected ? "hover" : "panel").draw(batch, x, y - button, content, button);
            if (i == CLOSE) font.draw(batch, "Close", x + 12, y - 9);
            else {
                var tool = TOOLS[i];
                icons.draw(batch, tool.ability(), x + 10, y - 25);
                truncate(font, batch, tool.label(), x + 32, y - 9, content * 2 / 5 - 32);
                truncate(font, batch, tool.hint(), x + content * 2 / 5, y - 9, content * 3 / 5 - 10);
            }
        }
        truncate(font, batch, "Arrows: choose   Enter: equip   Esc: close",
            x, top - 300, content);
        font.setColor(1, 1, 1, 1);
        title.setColor(1, 1, 1, 1);
    }

    private static void truncate(com.badlogic.gdx.graphics.g2d.BitmapFont font, SpriteBatch batch, String value,
                                 int x, int y, int width) {
        if (width > 0) font.draw(batch, value, x, y, 0, value.length(), width, Align.left, false, "...");
    }

    /** Tiny original wooden frame silhouette with metal tools; use Tiled object as its footprint. */
    public static void drawWorld(SpriteBatch batch, Texture pixel, RoomMap.Box bounds) {
        float x = (float) bounds.x(), y = (float) bounds.y();
        float w = (float) bounds.width(), h = (float) bounds.height();
        batch.begin();
        try {
            batch.setColor(.10f, .075f, .065f, .60f);
            batch.draw(pixel, x, y, w, h - 9f);
            batch.setColor(.35f, .20f, .14f, 1f);
            batch.draw(pixel, x + 2, y + 2, 3, h - 3f);
            batch.draw(pixel, x + w - 5, y + 2, 3, h - 3f);
            batch.setColor(.64f, .40f, .23f, 1f);
            batch.draw(pixel, x + 1, y + h - 5, w - 2, 3);
            batch.draw(pixel, x + 1, y + 5, w - 2, 2);
            batch.setColor(.76f, .82f, .88f, 1f);
            batch.draw(pixel, x + 8, y + 8, 2, h - 7f);
            batch.draw(pixel, x + 7, y + 8, 4, 1);
            batch.setColor(.93f, .71f, .42f, 1f);
            batch.draw(pixel, x + 15, y + 7, 2, h - 9f);
            batch.draw(pixel, x + 14, y + 7, 5, 1);
            batch.draw(pixel, x + 14, y + h - 2, 5, 1);
        } finally {
            batch.setColor(1, 1, 1, 1);
            batch.end();
        }
    }
}

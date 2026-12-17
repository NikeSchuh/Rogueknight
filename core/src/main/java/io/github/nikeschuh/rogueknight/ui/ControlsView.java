package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.input.KeyBindings;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;

public final class ControlsView {
    private static final int W = 592;
    private static final int H = 416;
    private static final int LEFT_COUNT = 8;
    private static final int START = 72;
    private static final int ROW = 31;
    private static final int BUTTON = 28;
    private static final int FOOTER = 352;
    public static final int DEFAULTS = Control.values().length;
    public static final int BACK = DEFAULTS + 1;
    public static final int ROWS = BACK + 1;
    private ControlsView() {}

    public static int rowAt(int width, int height, int left, int top) {
        int x = left - (width - W) / 2;
        int y = top - (height - H) / 2;
        int col = x >= 306 && x < 572 ? 1 : x >= 20 && x < 286 ? 0 : -1;
        if (col < 0) return -1;
        if (y >= FOOTER && y < FOOTER + BUTTON) return col == 0 ? DEFAULTS : BACK;
        int dy = y - START;
        if (dy < 0 || dy % ROW >= BUTTON || dy / ROW >= (col == 0 ? LEFT_COUNT : DEFAULTS - LEFT_COUNT)) return -1;
        int row = dy / ROW + col * LEFT_COUNT;
        return row < DEFAULTS ? row : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, int width, int height, KeyBindings keys, int selected,
                            boolean capturing, String notice) {
        int left = (width - W) / 2, top = (height + H) / 2;
        skin.getDrawable("menu-scrim").draw(batch, left, top - H, W, H);
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        title.draw(batch, "Controls", left + 20, top - 22);
        font.draw(batch, "Select an action, then press a new key.", left + 20, top - 53);
        var actions = Control.values();
        for (int i = 0; i < actions.length; i++) {
            var control = actions[i];
            int x = left + (i < LEFT_COUNT ? 20 : 306);
            int y = top - START - (i % LEFT_COUNT) * ROW - BUTTON;
            skin.getDrawable(i == selected ? "hover" : "panel").draw(batch, x, y, 266, BUTTON);
            font.draw(batch, control.label, x + 12, y + 23);
            String key = capturing && i == selected ? "Press key..." : keys.label(control);
            font.draw(batch, key, x + 138, y + 23, 116, Align.right, false);
        }
        button(batch, skin, left + 20, top - FOOTER - BUTTON, "Restore Defaults", selected == DEFAULTS);
        button(batch, skin, left + 306, top - FOOTER - BUTTON, "Back", selected == BACK);
        if (!notice.isEmpty()) {
            font.setColor(1f, .76f, .55f, 1f);
            font.draw(batch, notice, left + 20, top - 390);
        } else {
            font.draw(batch, "Arrows and Enter navigate menus. Esc cancels.", left + 20, top - 390);
        }
        font.setColor(1,1,1,1);
        title.setColor(1,1,1,1);
    }

    private static void button(SpriteBatch batch, Skin skin, int x, int y, String text, boolean selected) {
        skin.getDrawable(selected ? "hover" : "panel").draw(batch, x, y, 266, BUTTON);
        skin.getFont("small").draw(batch, text, x, y + 23, 266, Align.center, false);
    }
}

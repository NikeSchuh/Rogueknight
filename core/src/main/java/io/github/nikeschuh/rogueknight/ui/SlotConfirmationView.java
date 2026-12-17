package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;

public final class SlotConfirmationView {
    private static final int WIDTH = 448;
    private static final int HEIGHT = 172;
    private static final int BUTTON_BOTTOM = 33;
    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 36;
    private static final int BUTTON_MARGIN = 28;
    private SlotConfirmationView() {}

    private static int x(int width) { return (width - WIDTH) / 2; }
    private static int y(int height) { return (height - HEIGHT) / 2; }

    /** Returns -1 for no button, zero for Cancel, one for an explicit destructive button. */
    public static int buttonAt(int width, int height, int mouseX, int mouseY) {
        int relativeY = height - 1 - mouseY - y(height);
        if (relativeY < BUTTON_BOTTOM || relativeY >= BUTTON_BOTTOM + BUTTON_HEIGHT) return -1;
        int localX = mouseX - x(width);
        if (localX >= BUTTON_MARGIN && localX < BUTTON_MARGIN + BUTTON_WIDTH) return 0;
        int right = WIDTH - BUTTON_WIDTH - BUTTON_MARGIN;
        return localX >= right && localX < right + BUTTON_WIDTH ? 1 : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, int width, int height, TitleMenu.Confirmation state) {
        int left = x(width), bottom = y(height);
        skin.getDrawable("panel").draw(batch, left, bottom, WIDTH, HEIGHT);
        var heading = skin.getFont("value");
        var font = skin.getFont("small");
        heading.setColor(1f, .73f, .60f, 1f);
        heading.draw(batch, state.action().label + " Slot " + state.slot() + "?", left + 22, bottom + 149);
        font.setColor(skin.getColor("ivory"));
        String description = state.action() == TitleMenu.SlotAction.OVERWRITE
            ? "Start a new run in this slot. The current run will be replaced."
            : "Permanently remove this run and its last-good backup.";
        font.draw(batch, description, left + 22, bottom + 115, WIDTH - 44, Align.left, true);
        button(batch, skin, left + BUTTON_MARGIN, bottom + BUTTON_BOTTOM, "Cancel", !state.destructiveSelected());
        button(batch, skin, left + WIDTH - BUTTON_WIDTH - BUTTON_MARGIN, bottom + BUTTON_BOTTOM,
            state.action().label, state.destructiveSelected());
        font.draw(batch, "Left/Right select   |   Enter confirm   |   Esc cancel", left + 22, bottom + 24);
        heading.setColor(1,1,1,1);
        font.setColor(1,1,1,1);
    }

    private static void button(SpriteBatch batch, Skin skin, int x, int y, String label, boolean selected) {
        skin.getDrawable(selected ? "hover" : "panel").draw(batch, x, y, BUTTON_WIDTH, BUTTON_HEIGHT);
        skin.getFont("small").draw(batch, label, x, y + 26, BUTTON_WIDTH, Align.center, false);
    }
}

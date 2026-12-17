package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.display.DisplayOptions;

public final class DisplayOptionsView {
    private static final int W = 450;
    private static final int H = 340;
    private static final int START = 107;
    private static final int STEP = 46;
    private static final int BUTTON = 36;
    private DisplayOptionsView() {}

    public static int rowAt(int width, int height, int x, int y, boolean confirming) {
        int dy = y - (height - H) / 2 - START;
        int localX = x - (width - W) / 2;
        return localX >= 20 && localX < W - 20 && dy >= 0 && dy % STEP < BUTTON
            && dy / STEP < (confirming ? 2 : 4) ? dy / STEP : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, int width, int height, DisplayOptions options, int selection) {
        int left = (width - W) / 2, top = (height + H) / 2;
        skin.getDrawable("menu-scrim").draw(batch, left, top - H, W, H);
        var heading = skin.getFont("value");
        var font = skin.getFont("small");
        heading.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        heading.draw(batch, options.pending() ? "Keep this display mode?" : "Display", left + 20, top - 23);
        String[] labels;
        if (options.pending()) {
            font.draw(batch, "Reverts in " + options.secondsLeft() + " seconds unless you keep it.", left + 20, top - 60);
            labels = new String[]{"Revert", "Keep Changes"};
        } else {
            font.draw(batch, "Active: " + options.current().label() + "  " + options.current().resolution(), left + 20, top - 60);
            labels = new String[]{"Mode:  < " + options.draft().label() + " >", "Resolution:  < " + options.draft().resolution() + " >",
                "Apply", "Back"};
        }
        for (int i = 0; i < labels.length; i++) {
            int y = top - START - BUTTON - STEP * i;
            skin.getDrawable(i == selection ? "hover" : "panel").draw(batch, left + 20, y, W - 40, BUTTON);
            font.draw(batch, labels[i], left + 33, y + 26);
        }
        if (!options.notice().isEmpty()) {
            font.draw(batch, options.notice(), left + 20, top - 291, W - 40, Align.left, true);
        }
        font.draw(batch, options.pending() ? "Esc reverts immediately" : "Left/Right adjust   |   Enter select   |   Esc back",
            left + 20, top - 316);
        font.setColor(1,1,1,1);
        heading.setColor(1,1,1,1);
    }
}

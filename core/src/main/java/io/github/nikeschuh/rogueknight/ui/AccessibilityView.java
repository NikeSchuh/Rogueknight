package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import io.github.nikeschuh.rogueknight.access.AccessOptions;
import io.github.nikeschuh.rogueknight.access.TextReveal;

public final class AccessibilityView {
    private static final int W = 556;
    private static final int H = 420;
    private static final int START = 94;
    private static final int STEP = 33;
    private static final int BUTTON = 29;
    public static final int BACK = AccessOptions.Option.values().length;
    private AccessibilityView() {}

    public static int rowAt(int width, int height, int x, int y) {
        int offset = y - (height - H) / 2 - START;
        int localX = x - (width - W) / 2;
        return localX >= 20 && localX < W - 20 && offset >= 0 && offset / STEP <= BACK
            && offset % STEP < BUTTON ? offset / STEP : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, int width, int height, AccessOptions options,
                            int selected, double previewTime) {
        int left = (width - W) / 2, top = (height + H) / 2;
        skin.getDrawable("menu-scrim").draw(batch, left, top - H, W, H);
        var heading = skin.getFont("value");
        var font = skin.getFont("small");
        heading.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        heading.draw(batch, "Accessibility", left + 20, top - 22);
        font.draw(batch, "Applies to all save slots.", left + 20, top - 57);
        var fields = AccessOptions.Option.values();
        for (int i = 0; i <= BACK; i++) {
            int y = top - START - i * STEP - BUTTON;
            skin.getDrawable(i == selected ? "hover" : "panel").draw(batch, left + 20, y, W - 40, BUTTON);
            String label = i == BACK ? "Back" : fields[i].label + ":  < " + options.label(fields[i]) + " >";
            font.draw(batch, label, left + 32, y + 23);
        }
        font.setColor(.92f, .73f, .50f, 1f);
        font.draw(batch, TextReveal.at("Preview: The hearth is still warm.", previewTime, options.charsPerSecond()),
            left + 20, top - 367);
        font.setColor(skin.getColor("ivory"));
        font.draw(batch, "Left/Right adjust  |  Enter select  |  Esc back", left + 20, top - 396);
        font.setColor(1,1,1,1);
        heading.setColor(1,1,1,1);
    }
}

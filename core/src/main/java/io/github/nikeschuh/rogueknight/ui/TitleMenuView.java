package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import io.github.nikeschuh.rogueknight.save.SaveNotice;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import java.util.List;

/** Shared drawing and pointer geometry for the two button menus. */
public final class TitleMenuView {
    private static final int ROW_HEIGHT = 36;
    private static final int ROW_STEP = 35;
    private static final int TOP = 136;

    private TitleMenuView() {}

    private static float left(int width) { return Math.max(12, (width - 400) / 2f); }

    public static int rowAt(int width, int mouseX, int mouseY, int count) {
        float left = left(width);
        int step = count == 5 ? 46 : ROW_STEP;
        int dy = mouseY - TOP;
        int row = dy / step;
        return mouseX >= left && mouseX < width - left && dy >= 0
            && row < count && dy % step < (count == 5 ? ROW_HEIGHT : 31) ? row : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, int width, int height, TitleMenu menu,
                            List<SaveSlots.Summary> slots, SaveNotice notice, boolean damage, boolean interfaceSound) {
        boolean main = menu.page() == TitleMenu.Page.MAIN;
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        float left = left(width);
        float panelWidth = width - 2 * left;
        float bottom = main ? Math.max(4, height - 424) : Math.max(4, height - 465);
        skin.getDrawable("menu-scrim").draw(batch, left - 12, bottom, panelWidth + 24, height - 32 - bottom);
        title.setColor(skin.getColor("ivory"));
        title.draw(batch, main ? "ROGUEKNIGHT" : "OPTIONS", left, height - 56);
        font.setColor(.86f,.69f,.45f,1f);
        font.draw(batch, main ? "A tale of steel and embers" : "Gameplay, audio, and display settings", left, height - 90);

        if (main) {
            float portraitX = left + panelWidth - 68;
            skin.getDrawable("portrait").draw(batch, portraitX + 8, height - 108, 48, 48);
            skin.getDrawable("portrait-bezel").draw(batch, portraitX, height - 116, 64, 64);
        }

        String[] labels = main ? new String[]{"New Game", "Continue", "Load Game", "Options", "Quit"}
            : new String[]{"Damage numbers: " + (damage ? "On" : "Off"),
                "Interface sounds: " + (interfaceSound ? "On" : "Off"), "Audio", "Display", "Controls", "Accessibility", "Back"};
        int step = main ? 46 : ROW_STEP;
        for (int i = 0; i < labels.length; i++) {
            boolean enabled = !main || switch (TitleMenu.Command.values()[i]) {
                case CONTINUE -> TitleMenu.continueSlot(slots).isPresent();
                case NEW_GAME -> true;
                default -> true;
            };
            int rowHeight = main ? ROW_HEIGHT : 31;
            float y = height - TOP - rowHeight - i * step;
            skin.getDrawable(i == menu.selected() ? "hover" : "panel").draw(batch, left, y, panelWidth, rowHeight);
            if (enabled) font.setColor(skin.getColor("ivory"));
            else font.setColor(.58f,.57f,.55f,1f);
            String suffix = enabled ? "" : "  (no usable save)";
            font.draw(batch, labels[i] + suffix, left + 14, y + 26);
        }
        font.setColor(skin.getColor("ivory"));
        font.draw(batch, "Up/Down select   |   Enter confirm   |   Esc " + (main ? "quit" : "back"),
            left, height - (TOP + labels.length * step + 17));
        if (!notice.title().isEmpty()) {
            font.setColor(1f, .68f, .52f, 1f);
            font.draw(batch, notice.title(), left, height - (TOP + labels.length * step + 46));
        }
        font.setColor(1, 1, 1, 1);
        title.setColor(1, 1, 1, 1);
    }
}

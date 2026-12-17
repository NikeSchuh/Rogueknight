package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;

public final class PauseMenuView {
    private static final int WIDTH = 448;
    private static final int HEIGHT = 342;
    private static final int ROW_HEIGHT = 36;
    private static final int ROW_STEP = 46;
    private static int step(PauseMenu menu) { return menu.page() == PauseMenu.Page.OPTIONS ? 30 : menu.page() == PauseMenu.Page.MAIN ? 43 : ROW_STEP; }
    private PauseMenuView() {}

    private static int x(int width) { return (width - WIDTH) / 2; }
    private static int panelHeight(PauseMenu menu) { return menu.page() == PauseMenu.Page.MAIN ? 414 : HEIGHT; }
    private static int y(int height, PauseMenu menu) { return (height - panelHeight(menu)) / 2; }
    private static int firstButtonTop(int height, PauseMenu menu) {
        return y(height, menu) + panelHeight(menu) - (menu.confirmation() ? 176 : menu.page() == PauseMenu.Page.OPTIONS ? 90 : 100);
    }

    public static int rowAt(int width, int height, int mouseX, int mouseY, PauseMenu menu) {
        int dy = firstButtonTop(height, menu) - (height - 1 - mouseY) - 1;
        int row = dy / step(menu);
        return mouseX >= x(width) + 22 && mouseX < x(width) + WIDTH - 22
            && dy >= 0 && row < menu.rows() && dy % step(menu) < (menu.page() == PauseMenu.Page.OPTIONS ? 28 : ROW_HEIGHT) ? row : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, Texture pixel, int width, int height, PauseMenu menu,
                            String shrine, boolean damage, boolean interfaceSound, String error, io.github.nikeschuh.rogueknight.audio.VolumeOptions audio,
                            io.github.nikeschuh.rogueknight.display.DisplayOptions display, int displaySelection,
                            io.github.nikeschuh.rogueknight.input.ActionInput input, int controlSelection, String controlNotice,
                            io.github.nikeschuh.rogueknight.access.AccessOptions access, int accessSelection, double accessPreview) {
        batch.setColor(0, 0, 0, .54f);
        batch.draw(pixel, 0, 0, width, height);
        batch.setColor(1,1,1,1);

        if (menu.page() == PauseMenu.Page.AUDIO) {
            VolumeOptionsView.draw(batch, skin, width, height, audio);
            return;
        }
        if (menu.page() == PauseMenu.Page.DISPLAY) {
            DisplayOptionsView.draw(batch, skin, width, height, display, displaySelection);
            return;
        }
        if (menu.page() == PauseMenu.Page.CONTROLS) {
            ControlsView.draw(batch, skin, width, height, input.bindings(), controlSelection, input.capturingKey(), controlNotice);
            return;
        }
        if (menu.page() == PauseMenu.Page.ACCESSIBILITY) {
            AccessibilityView.draw(batch, skin, width, height, access, accessSelection, accessPreview);
            return;
        }
        int left = x(width), top = y(height, menu) + panelHeight(menu), textX = left + 22;
        int content = WIDTH - 44;
        skin.getDrawable("menu-scrim").draw(batch, left, y(height, menu), WIDTH, panelHeight(menu));
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        String[] labels;
        switch (menu.page()) {
            case MAIN -> {
                title.draw(batch, "Paused", textX, top - 26);
                font.draw(batch, "Last shrine: " + shrine, textX, top - 58);
                labels = new String[]{"Resume", "Options", "Return to Shrine", "Save and Quit", "Ability Loadout", "World Map"};
            }
            case OPTIONS -> {
                title.draw(batch, "Options", textX, top - 26);
                font.draw(batch, "Gameplay, audio, and display settings", textX, top - 58);
                labels = new String[]{"Damage numbers: " + (damage ? "On" : "Off"),
                    "Interface sounds: " + (interfaceSound ? "On" : "Off"), "Audio", "Display", "Controls", "Accessibility", "Back"};
            }
            case RETURN_TO_SHRINE -> {
                title.draw(batch, "Return to Shrine?", textX, top - 26);
                font.draw(batch, "Resume at " + shrine + ".", textX, top - 62, content, Align.left, true);
                font.draw(batch, "Ordinary fights reset. Your discoveries and choices stay. This does not save.",
                    textX, top - 112, content, Align.left, true);
                labels = new String[]{"Cancel", "Return to Shrine"};
            }
            case SAVE_AND_QUIT -> {
                title.draw(batch, "Save and Quit?", textX, top - 26);
                font.draw(batch, "Continue will resume at " + shrine + ", not where you paused.",
                    textX, top - 62, content, Align.left, true);
                font.draw(batch, "Your progress is saved before the game closes.", textX, top - 120, content, Align.left, true);
                labels = new String[]{"Cancel", "Save and Quit"};
            }
            case CLOSED -> { return; }
            default -> throw new IllegalStateException("Unknown pause menu state");
        }
        int rowTop = firstButtonTop(height, menu);
        for (int i = 0; i < labels.length; i++) {
            int rowHeight = menu.page() == PauseMenu.Page.OPTIONS ? 28 : ROW_HEIGHT;
            skin.getDrawable(i == menu.selected() ? "hover" : "panel")
                .draw(batch, textX, rowTop - rowHeight, content, rowHeight);
            font.draw(batch, labels[i], textX + 13, rowTop - 9);
            rowTop -= step(menu);
        }
        if (!error.isEmpty()) {
            font.setColor(1f, .68f, .54f, 1f);
            font.draw(batch, error, textX, y(height, menu) + 55, content, Align.left, true);
            font.setColor(skin.getColor("ivory"));
        }
        font.draw(batch, "Up/Down select   |   Enter confirm   |   Esc back", textX, y(height, menu) + 31);
        font.setColor(1,1,1,1);
        title.setColor(1,1,1,1);
    }
}

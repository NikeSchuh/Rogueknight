package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.audio.VolumeOptions;
import io.github.nikeschuh.rogueknight.audio.VolumeOptions.Channel;

public final class VolumeOptionsView {
    private static final int WIDTH = 448;
    private static final int HEIGHT = 370;
    private static final int FIRST_ROW = 84;
    private static final int ROW = 38;
    private static final int TRACK_X = 151;
    private static final int TRACK_WIDTH = 201;
    private static final int BUTTON_Y = 282;
    private static final int BUTTON_H = 36;
    private static final int BUTTON_W = 185;
    private VolumeOptionsView() {}

    private static int left(int width) { return (width - WIDTH) / 2; }
    private static int top(int height) { return (height - HEIGHT) / 2; }

    public static int rowAt(int width, int height, int mouseX, int mouseY) {
        int x = mouseX - left(width);
        int y = mouseY - top(height);
        int dy = y - FIRST_ROW;
        if (x >= 20 && x < WIDTH - 20 && dy >= 0 && dy < ROW * Channel.values().length && dy % ROW < 34) {
            return dy / ROW;
        }
        if (y >= BUTTON_Y && y < BUTTON_Y + BUTTON_H) {
            if (x >= 20 && x < 20 + BUTTON_W) return Channel.values().length;
            if (x >= WIDTH - 20 - BUTTON_W && x < WIDTH - 20) return Channel.values().length + 1;
        }
        return -1;
    }

    public static boolean onTrack(int width, int mouseX) {
        int x = mouseX - left(width);
        return x >= TRACK_X - 6 && x <= TRACK_X + TRACK_WIDTH + 6;
    }

    public static int sliderValue(int width, int mouseX) {
        return Math.round((mouseX - left(width) - TRACK_X) * 100f / TRACK_WIDTH);
    }

    public static void draw(SpriteBatch batch, Skin skin, int width, int height, VolumeOptions options) {
        int x = left(width), top = height - top(height);
        skin.getDrawable("menu-scrim").draw(batch, x, top - HEIGHT, WIDTH, HEIGHT);
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        title.draw(batch, "Audio", x + 20, top - 22);
        font.draw(batch, "Changes preview live. Apply to keep them.", x + 20, top - 53);
        var channels = Channel.values();
        for (int i = 0; i < channels.length; i++) {
            var channel = channels[i];
            int y = top - FIRST_ROW - i * ROW - 34;
            skin.getDrawable(i == options.selected() ? "hover" : "panel").draw(batch, x + 20, y, WIDTH - 40, 34);
            int value = options.value(channel);
            int fill = Math.round(TRACK_WIDTH * value / 100f);
            skin.getDrawable("disabled").draw(batch, x + TRACK_X, y + 13, TRACK_WIDTH, 8);
            if (fill > 0) skin.getDrawable("down").draw(batch, x + TRACK_X, y + 13, fill, 8);
            skin.getDrawable("hover").draw(batch, x + TRACK_X + fill - 4, y + 9, 8, 16);
            font.draw(batch, channel.label, x + 30, y + 25);
            font.draw(batch, value + "%", x + 368, y + 25, 45, Align.right, false);
        }
        int y = top - BUTTON_Y - BUTTON_H;
        button(batch, skin, x + 20, y, "Apply", options.selected() == channels.length);
        button(batch, skin, x + WIDTH - 20 - BUTTON_W, y, "Cancel", options.selected() == channels.length + 1);
        font.draw(batch, "Left/Right adjust   |   Enter preview   |   Esc cancel", x + 20, top - 337);
        font.setColor(1,1,1,1);
        title.setColor(1,1,1,1);
    }

    private static void button(SpriteBatch batch, Skin skin, int x, int y, String text, boolean selected) {
        skin.getDrawable(selected ? "hover" : "panel").draw(batch, x, y, BUTTON_W, BUTTON_H);
        skin.getFont("small").draw(batch, text, x, y + 26, BUTTON_W, Align.center, false);
    }
}

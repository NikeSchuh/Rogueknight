package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import io.github.nikeschuh.rogueknight.assets.DialoguePortraits;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.dialogue.DialoguePanelState;

public final class DialoguePanel {
    public static final int CLOSE = -3;
    public static final int OUTSIDE = -2;
    public static final int REVEAL = -1;
    public static final ContentId ROWAN = new ContentId("rogueknight:speaker/rowan");
    public static final ContentId ELIN = new ContentId("rogueknight:speaker/elin");
    public static final int MIN_DESKTOP_WIDTH = 640;
    public static final int MIN_DESKTOP_HEIGHT = 420;
    public static final String READY_HINT = "Arrows/Wheel: Browse | Enter: OK | Esc: Exit";
    public static final String REVEAL_HINT = "Enter or click: Reveal line  |  Esc: Close";
    private static final int ROW = 36;
    private static final int HEADER = 146;
    private static final int PAD = 18;

    private static final int BODY_INDENT = 100;
    private static final int NAME_TOP = 25;
    private static final int BODY_TOP = 57;
    private static final int CLOSE_WIDTH = 74;
    private static final int ROW_PADDING = 4;
    private static final int REPLY_HORIZONTAL_PADDING = 24;
    private static final int FOOTER_PADDING = 42;

    public record TextLimits(int nameWidth, int nameHeight, int bodyWidth, int bodyHeight,
                             int replyWidth, int replyHeight, int footerWidth) {}

    private record Layout(int left, int bottom, int width, int height, int rows) {
        int top() { return bottom + height; }
        static Layout at(int width, int height) {
            int w = Math.min(780, width - 32);
            int rows = Math.max(2, Math.min(4, (height - HEADER - 106) / ROW));
            return new Layout((width - w) / 2, 24, w, HEADER + ROW * rows + FOOTER_PADDING, rows);
        }
    }

    private DialoguePanel() {}

    public static TextLimits textLimits(int width, int height, int options) {
        var box = Layout.at(width, height);
        int inner = box.width - 2 * PAD;
        return new TextLimits(inner - BODY_INDENT - CLOSE_WIDTH - 12, BODY_TOP - NAME_TOP - 6,
            inner - BODY_INDENT, HEADER - BODY_TOP - 10,
            inner - REPLY_HORIZONTAL_PADDING, ROW - ROW_PADDING - 8,
            inner - (options > box.rows ? 115 : 0));
    }

    public static int rows(int width, int height) { return Layout.at(width, height).rows; }

    public static int hit(DialoguePanelState state, int width, int height, int x, int screenY, int speed) {
        var box = Layout.at(width, height);
        int y = height - screenY;
        if (x < box.left + PAD || x >= box.left + box.width - PAD || y < box.bottom || y >= box.top()) return OUTSIDE;
        if (x >= box.left + box.width - PAD - CLOSE_WIDTH && y <= box.top() - 13 && y >= box.top() - 47) return CLOSE;
        if (!state.revealed(speed)) return REVEAL;
        int offset = box.top() - HEADER - y;
        if (offset >= 0 && offset < box.rows * ROW && offset % ROW < ROW - ROW_PADDING) {
            int row = state.first(box.rows) + offset / ROW;
            if (row < state.options()) return row;
        }
        return OUTSIDE;
    }

    public static void draw(SpriteBatch batch, Skin skin, Texture pixel, int width, int height,
                            DialoguePanelState state, int speed) {
        var box = Layout.at(width, height);
        var page = state.page();
        var limits = textLimits(width, height, state.options());
        batch.setColor(0, 0, 0, .35f);
        batch.draw(pixel, 0, 0, width, height);
        batch.setColor(1, 1, 1, 1);
        skin.getDrawable("menu-scrim").draw(batch, box.left, box.bottom, box.width, box.height);
        int px = box.left + PAD, py = box.top() - 104;
        skin.getDrawable("panel").draw(batch, px, py, 82, 82);
        String portrait = DialoguePortraits.key(page.portrait(), page.nodeId());
        if (portrait != null && skin.has(portrait, Drawable.class)) {
            skin.getDrawable(portrait).draw(batch, px + 9, py + 9, 64, 64);
        } else if (ROWAN.equals(page.portrait())) skin.getDrawable("portrait").draw(batch, px + 9, py + 9, 64, 64);
        else if (ELIN.equals(page.portrait())) ElinPortrait.draw(batch, pixel, px + 9, py + 9);
        skin.getDrawable("portrait-bezel").draw(batch, px, py, 82, 82);
        var text = skin.getFont("small");
        var name = skin.getFont("value");
        name.setColor(1f, .8f, .51f, 1f);
        name.draw(batch, page.speaker(), px + BODY_INDENT, box.top() - NAME_TOP);
        name.setColor(1, 1, 1, 1);
        text.setColor(skin.getColor("ivory"));
        int closeX = box.left + box.width - PAD - CLOSE_WIDTH;
        skin.getDrawable("panel").draw(batch, closeX, box.top() - 47, CLOSE_WIDTH, 34);
        text.draw(batch, "Close", closeX, box.top() - 22, CLOSE_WIDTH, Align.center, false);
        text.draw(batch, state.text(speed), px + BODY_INDENT, box.top() - BODY_TOP, limits.bodyWidth, Align.left, true);

        boolean ready = state.revealed(speed);
        if (ready) {
            int first = state.first(box.rows);
            for (int i = first; i < Math.min(first + box.rows, state.options()); i++) {
                int y = box.top() - HEADER - (i - first + 1) * ROW;
                skin.getDrawable(i == state.selected() ? "hover" : "panel").draw(batch, px, y + 4, box.width - 2 * PAD, ROW - ROW_PADDING);
                String label = (i == state.selected() ? ">  " : "    ") + state.option(i);
                var layout = new GlyphLayout();
                layout.setText(text, label, 0, label.length(), text.getColor(), limits.replyWidth, Align.left, false, "...");
                text.draw(batch, layout, px + 12, y + 26);
            }
            if (state.options() > box.rows) {
                String range = (first + 1) + "-" + Math.min(state.options(), first + box.rows) + " of " + state.options();
                text.draw(batch, range, px, box.bottom + 27, box.width - 2 * PAD, Align.right, false);
            }
        }
        text.draw(batch, ready ? READY_HINT : REVEAL_HINT, px, box.bottom + 27);
        text.setColor(1, 1, 1, 1);
    }
}

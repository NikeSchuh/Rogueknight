package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.world.MinimapModel;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.function.Predicate;

/** Screen-space minimap; sprites and geometry are clipped in logical pixels (including on HiDPI). */
public final class MinimapView {
    private static final int RIGHT = 18, HEIGHT = 86;
    private static final int PADDING = 5;
    private static final float MIN_WORLD_SCALE = .18f;
    private static final int MAP_TOP = 106;
    public static final int TRAINING_HUD_SHIFT = 92;
    // 7 pixels tall and legible without color: north tip, broad body, flat tail.
    private static final int[] ARROW_ROWS = { 0b00100, 0b01110, 0b11111, 0b00100, 0b00100, 0b00100, 0b00100 };

    public record Frame(int x, int y, int width, int height) {
        int left() { return x + PADDING; }
        int bottom() { return y + PADDING; }
        int contentWidth() { return width - 2 * PADDING; }
        int contentHeight() { return height - 2 * PADDING; }
    }

    public record Projection(Frame frame, float scale, float worldLeft, float worldBottom) {
        float worldRight() { return worldLeft + frame.contentWidth() / scale; }
        float worldTop() { return worldBottom + frame.contentHeight() / scale; }
        int x(float worldX) { return Math.round(frame.left() + (worldX - worldLeft) * scale); }
        int y(float worldY) { return Math.round(frame.bottom() + (worldY - worldBottom) * scale); }
    }

    private MinimapView() {}

    public static Frame layout(int width, int height) {
        int panelWidth = width < 800 ? 116 : 134;
        return new Frame(width - RIGHT - panelWidth, height - MAP_TOP - HEIGHT, panelWidth, HEIGHT);
    }

    public static Projection project(Frame frame, float width, float height, float x, float y) {
        float fit = Math.min(frame.contentWidth() / width, frame.contentHeight() / height);
        float scale = Math.max(MIN_WORLD_SCALE, fit);
        float visibleWidth = frame.contentWidth() / scale, visibleHeight = frame.contentHeight() / scale;
        return new Projection(frame, scale, camera(x, width, visibleWidth), camera(y, height, visibleHeight));
    }

    private static float camera(float focus, float size, float visible) {
        if (visible >= size) return (size - visible) * .5f;
        return Math.max(0, Math.min(size - visible, focus - visible * .5f));
    }

    /** Draw with the active batch's logical-window orthographic projection and full-window viewport. */
    public static void draw(SpriteBatch batch, Texture pixel, MinimapModel model, Predicate<String> exitAllowed,
                            int width, int height, double playerX, double playerY, ActorFacing facing) {
        var frame = layout(width, height);
        if (frame.x < 0 || frame.y < 48) return;
        float oldColor = batch.getPackedColor();
        batch.setColor(.39f, .32f, .25f, .96f);
        batch.draw(pixel, frame.x, frame.y, frame.width, frame.height);
        batch.setColor(.073f, .064f, .091f, .94f);
        batch.draw(pixel, frame.x + 1, frame.y + 1, frame.width - 2, frame.height - 2);
        batch.setColor(.047f, .043f, .064f, .97f);
        batch.draw(pixel, frame.left(), frame.bottom(), frame.contentWidth(), frame.contentHeight());
        batch.flush();
        var bounds = new Rectangle(frame.left(), frame.bottom(), frame.contentWidth(), frame.contentHeight());
        if (!ScissorStack.pushScissors(bounds)) {
            batch.setPackedColor(oldColor);
            return;
        }
        try {
            var p = project(frame, model.width(), model.height(), (float) playerX, (float) playerY);
            var terrain = model.terrain(p.worldLeft(), p.worldBottom(), p.worldRight(), p.worldTop());
            batch.setColor(.25f, .22f, .31f, 1);
            for (var box : terrain.floor()) rectangle(batch, pixel, p, box);
            batch.setColor(.65f, .58f, .65f, 1);
            for (var box : terrain.walls()) rectangle(batch, pixel, p, box);
            for (var mark : model.markers(exitAllowed)) {
                int x = p.x(mark.x()), y = p.y(mark.y());
                if (mark.kind() == MinimapModel.Kind.SHRINE) {
                    batch.setColor(.96f, .65f, .29f, 1);
                    batch.draw(pixel, x - 1, y - 3, 3, 7);
                    batch.draw(pixel, x - 3, y - 1, 7, 3);
                } else {
                    batch.setColor(.43f, .83f, .79f, 1);
                    batch.draw(pixel, x - 3, y - 3, 7, 7);
                    batch.setColor(.05f, .12f, .16f, 1);
                    batch.draw(pixel, x - 1, y - 1, 3, 3);
                }
            }
            int cx = p.x((float) playerX), cy = p.y((float) playerY);
            batch.setColor(.09f, .07f, .14f, 1);
            batch.draw(pixel, cx - 4, cy - 4, 9, 9);
            batch.setColor(.97f, .93f, .84f, 1);
            arrow(batch, pixel, cx, cy, facing);
        } finally {
            batch.flush();
            ScissorStack.popScissors();
            batch.setPackedColor(oldColor);
        }
    }

    private static void rectangle(SpriteBatch batch, Texture pixel, Projection p, RoomMap.Box box) {
        int x = p.x(box.x()), y = p.y(box.y());
        int w = Math.max(1, p.x(box.x() + box.width()) - x);
        int h = Math.max(1, p.y(box.y() + box.height()) - y);
        batch.draw(pixel, x, y, w, h);
    }

    private static void arrow(SpriteBatch batch, Texture pixel, int x, int y, ActorFacing facing) {
        arrow(batch, pixel, x, y, facing, 1);
    }

    static void arrow(SpriteBatch batch, Texture pixel, int x, int y, ActorFacing facing, int size) {
        for (int row = 0; row < ARROW_ROWS.length; row++) for (int column = 0; column < 5; column++) {
            if ((ARROW_ROWS[row] & 1 << column) == 0) continue;
            int dx = column - 2, dy = 3 - row;
            int px = x + size * switch (facing) {
                case NORTH -> dx;
                case SOUTH -> -dx;
                case EAST -> dy;
                case WEST -> -dy;
            };
            int py = y + size * switch (facing) {
                case NORTH -> dy;
                case SOUTH -> -dy;
                case EAST -> -dx;
                case WEST -> dx;
            };
            batch.draw(pixel, px, py, size, size);
        }
    }
}

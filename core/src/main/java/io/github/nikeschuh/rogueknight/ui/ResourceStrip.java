package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;

/** Slim iron frame with a pixel-aligned, clamped fill. */
final class ResourceStrip extends Widget {
    private final Drawable frame;
    private final TextureRegion pixel;
    private final Color tint;
    private int current;
    private int maximum;

    ResourceStrip(Drawable frame, TextureRegion pixel, String tint) {
        this.frame = frame;
        this.pixel = pixel;
        this.tint = Color.valueOf(tint);
    }

    void update(int current, int maximum) {
        this.current = current;
        this.maximum = maximum;
    }

    static int fillWidth(int innerWidth, int current, int maximum) {
        if (maximum <= 0 || current <= 0) return 0;
        return (int) ((long) innerWidth * Math.min(current, maximum) / maximum);
    }

    @Override public float getPrefWidth() { return 100; }
    @Override public float getPrefHeight() { return 12; }

    @Override public void draw(Batch batch, float parentAlpha) {
        int x = Math.round(getX());
        int y = Math.round(getY());
        int width = Math.round(getWidth());
        batch.setColor(1, 1, 1, parentAlpha);
        frame.draw(batch, x, y, width, getHeight());
        int filled = fillWidth(Math.max(0, width - 8), current, maximum);
        if (filled > 0) {
            batch.setColor(tint.r, tint.g, tint.b, parentAlpha);
            batch.draw(pixel, x + 4, y + 4, filled, 4);
        }
        batch.setColor(Color.WHITE);
    }
}

package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;

/** Darkens the covered part of a socket; a hard lock covers the entire icon. */
final class ActionMask extends Widget {
    private final TextureRegion pixel;
    private float fraction;
    private boolean hardLock;

    ActionMask(TextureRegion pixel) { this.pixel = pixel; }

    void update(float fraction, boolean hardLock) {
        this.fraction = fraction;
        this.hardLock = hardLock;
    }

    @Override public void draw(Batch batch, float parentAlpha) {
        if (!hardLock && fraction <= 0f) return;
        int left = Math.round(getX()) + 3;
        int bottom = Math.round(getY()) + 3;
        int width = Math.max(0, Math.round(getWidth()) - 6);
        int innerHeight = Math.max(0, Math.round(getHeight()) - 6);
        int height = hardLock ? innerHeight : (int) Math.ceil(innerHeight * Math.min(1f, fraction));
        batch.setColor(.06f, .07f, .10f, .78f * parentAlpha);
        batch.draw(pixel, left, bottom, width, height);
        if (!hardLock) {
            batch.setColor(.69f, .78f, .88f, .85f * parentAlpha);
            batch.draw(pixel, left, bottom + height - 1, width, 1);
        }
        batch.setColor(Color.WHITE);
    }
}

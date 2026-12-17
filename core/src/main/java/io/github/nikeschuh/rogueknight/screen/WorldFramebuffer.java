package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/** Owns the world render target and presents it before any window-resolution UI draws. */
final class WorldFramebuffer implements Disposable {
    private final FrameBuffer buffer = new FrameBuffer(Pixmap.Format.RGBA8888,
        WorldViewport.WIDTH, WorldViewport.HEIGHT, false);
    private final Matrix4 projection = new Matrix4();
    private final Color previousColor = new Color();
    private final TextureRegion image = new TextureRegion();

    void begin() { buffer.begin(); }

    // FrameBuffer.end() restores the full physical backbuffer viewport.
    void end() { buffer.end(); }

    void present(SpriteBatch batch, WorldViewport.Bounds bounds) {
        present(batch, bounds, null);
    }

    void present(SpriteBatch batch, WorldViewport.Bounds bounds, WorldLighting lights) {
        if (bounds.width() <= 0 || bounds.height() <= 0) return;
        Texture color = buffer.getColorBufferTexture();
        // A managed framebuffer can get a new color texture after GL context loss.
        if (image.getTexture() != color) {
            color.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            image.setRegion(color);
            image.flip(false, true);
        }
        projection.setToOrtho2D(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        batch.setProjectionMatrix(projection);
        previousColor.set(batch.getColor());
        boolean wasBlending = batch.isBlendingEnabled();
        batch.setColor(Color.WHITE);
        batch.disableBlending();
        var previousShader = batch.getShader();
        if (lights != null) batch.setShader(lights.shader());
        batch.begin();
        try {
            if (lights != null) lights.bindForComposite();
            batch.draw(image, bounds.x(), bounds.y(), bounds.width(), bounds.height());
        } finally {
            batch.end();
            if (lights != null) batch.setShader(previousShader);
            if (wasBlending) batch.enableBlending();
            batch.setColor(previousColor);
        }
    }

    @Override
    public void dispose() { buffer.dispose(); }
}

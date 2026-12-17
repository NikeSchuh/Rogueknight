package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ScreenUtils;

/** Pixel-aligned emission in RGB and independent fog-protection coverage in alpha. */
final class WorldEmissive implements Disposable {
    private static final int TEXTURE_UNIT = 2;
    private final FrameBuffer buffer = new FrameBuffer(Pixmap.Format.RGBA8888,
        WorldViewport.WIDTH, WorldViewport.HEIGHT, false);
    private Texture sampled;
    private boolean ready;

    void render(SpriteBatch batch, Runnable sources, Runnable emissionProtection, Runnable fogProtection) {
        int src = batch.getBlendSrcFunc(), dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha(), dstAlpha = batch.getBlendDstFuncAlpha();
        float packed = batch.getPackedColor();
        boolean blending = batch.isBlendingEnabled();
        ready = false;
        buffer.begin();
        try {
            ScreenUtils.clear(0, 0, 0, 0);
            batch.enableBlending();
            batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ZERO, GL20.GL_ONE);
            sources.run();
            batch.setBlendFunctionSeparate(GL20.GL_ZERO, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ZERO, GL20.GL_ONE);
            emissionProtection.run();
            if (fogProtection != null) {
                batch.setBlendFunctionSeparate(GL20.GL_ZERO, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
                fogProtection.run();
            }
            ready = true;
        } finally {
            batch.setPackedColor(packed);
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
            if (!blending) batch.disableBlending();
            buffer.end();
        }
    }

    void bindForComposite(ShaderProgram shader) {
        var texture = buffer.getColorBufferTexture();
        if (sampled != texture) {
            texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            sampled = texture;
        }
        texture.bind(TEXTURE_UNIT);
        shader.setUniformi("u_emissive", TEXTURE_UNIT);
        shader.setUniformf("u_emissiveEnabled", ready ? 1f : 0f);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
    }

    @Override public void dispose() { buffer.dispose(); }
}

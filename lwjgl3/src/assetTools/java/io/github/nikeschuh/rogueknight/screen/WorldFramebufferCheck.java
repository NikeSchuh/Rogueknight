package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.ScreenUtils;
import org.lwjgl.opengl.GL30;

/** Exercises the actual GPU framebuffer and composite at multiple window sizes. */
public final class WorldFramebufferCheck extends ApplicationAdapter {
    private static final int[][] SIZES = {{1280, 720}, {1001, 701}, {320, 320}};
    private static final int RED = 0xff0000ff, GREEN = 0x00ff00ff, BLUE = 0x0000ffff, BLACK = 0x000000ff;
    private final WorldViewport view = new WorldViewport();
    private WorldFramebuffer world;
    private SpriteBatch batch;
    private int step, framebuffer, color;

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Framebuffer Verification");
        config.setWindowedMode(SIZES[0][0], SIZES[0][1]);
        config.setHdpiMode(HdpiMode.Pixels);
        config.disableAudio(true);
        new Lwjgl3Application(new WorldFramebufferCheck(), config);
    }

    @Override public void create() {
        world = new WorldFramebuffer();
        batch = new SpriteBatch();
    }

    @Override public void render() {
        int width = Gdx.graphics.getBackBufferWidth(), height = Gdx.graphics.getBackBufferHeight();
        if (width != SIZES[step][0] || height != SIZES[step][1]) return;
        view.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), width, height);
        ScreenUtils.clear(0, 0, 0, 1);
        world.begin();
        try {
            var viewport = BufferUtils.newIntBuffer(16);
            Gdx.gl.glGetIntegerv(GL20.GL_VIEWPORT, viewport);
            require(viewport.get(2) == 640 && viewport.get(3) == 360, "World target is not 640×360");
            int activeFramebuffer = GL30.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            int activeColor = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_FRAMEBUFFER,
                GL30.GL_COLOR_ATTACHMENT0, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
            require(activeFramebuffer != 0 && activeColor != 0, "World is not rendering offscreen");
            if (step == 0) {
                framebuffer = activeFramebuffer;
                color = activeColor;
            }
            require(activeFramebuffer == framebuffer && activeColor == color, "Resize recreated a GL resource");
            ScreenUtils.clear(0, 0, 1, 1);
            Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
            Gdx.gl.glScissor(0, 0, 1, 1);
            ScreenUtils.clear(1, 0, 0, 1);
            Gdx.gl.glScissor(0, 359, 1, 1);
            ScreenUtils.clear(0, 1, 0, 1);
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        } finally {
            world.end();
        }
        var bounds = view.bounds();
        world.present(batch, bounds);
        if (step < 2) {
            int scale = bounds.width() / 640;
            for (int x = 0; x < scale; x++) {
                for (int y = 0; y < scale; y++) {
                    require(pixel(bounds.x() + x, bounds.y() + y) == RED, "Bottom texel not replicated");
                    require(pixel(bounds.x() + x, bounds.y() + bounds.height() - y - 1) == GREEN,
                        "Top texel not replicated or upside down");
                }
            }
            require(pixel(bounds.x() + scale, bounds.y()) == BLUE, "Adjacent texels bled together");
        } else {
            require(bounds.equals(new WorldViewport.Bounds(0, 70, 320, 180)), "Wrong below-1× presentation bounds");
            require(pixel(160, 160) == BLUE, "World missing after below-1× resize");
        }
        if (step > 0) require(pixel(0, 0) == BLACK, "Letterbox was overwritten");
        if (++step < SIZES.length) {
            require(Gdx.graphics.setWindowedMode(SIZES[step][0], SIZES[step][1]), "Window resize failed");
        } else {
            Gdx.app.exit();
        }
    }

    @Override public void dispose() {
        world.dispose();
        batch.dispose();
        require(!GL30.glIsFramebuffer(framebuffer) && !Gdx.gl.glIsTexture(color), "World GL resources leaked");
        Gdx.app.log("Framebuffer", "Verified 640×360 rendering, upright nearest presentation, two resizes, and GL disposal.");
    }

    private static int pixel(int x, int y) {
        byte[] rgba = ScreenUtils.getFrameBufferPixels(x, y, 1, 1, false);
        return (rgba[0] & 255) << 24 | (rgba[1] & 255) << 16 | (rgba[2] & 255) << 8 | (rgba[3] & 255);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}

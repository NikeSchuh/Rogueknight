package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint;
import io.github.nikeschuh.rogueknight.content.ContentLoader;

/** Pixel check of the actual sprite burst renderer under a hostile ground warning. */
public final class EffectPoolRenderCheck extends ApplicationAdapter {
    private static final Point ANCHOR = new Point(105.5, 105.5);
    private final GroundWarningRenderer warning = new GroundWarningRenderer(new GroundFootprint.Circle(ANCHOR, 11.5), ANCHOR);
    private final WorldDecorations decorations = new WorldDecorations();
    private GameAssets assets;
    private WorldFramebuffer framebuffer;
    private SpriteBatch batch;
    private Texture pixel;

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Effect Pool Verification");
        config.setWindowedMode(640, 360);
        config.disableAudio(true);
        new Lwjgl3Application(new EffectPoolRenderCheck(), config);
    }

    @Override public void create() {
        assets = new GameAssets(false, ContentLoader.loadBundled());
        framebuffer = new WorldFramebuffer();
        batch = new SpriteBatch();
        var pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.drawPixel(0, 0, 0xffffffff);
        pixel = new Texture(pixmap);
        pixmap.dispose();
    }

    @Override public void render() {
        if (!assets.update()) return;
        byte[] before = draw();
        require((rgba(before, 116, 105) >>> 24) > 180, "The fixture did not paint the hostile outline");
        require((rgba(before, 94, 129) >>> 24) > 200, "The fixture did not paint the countdown");
        for (int i = 0; i < 10_000; i++) decorations.castBurst(118 + i % 4, 105 + i % 3, 8);
        byte[] during = draw();
        require(decorations.castCount() == WorldDecorations.MAX_CASTS, "A cast bypassed the cap");
        require(rgba(before, 116, 105) == rgba(during, 116, 105), "The hostile outline pixel changed");
        require(rgba(before, 94, 129) == rgba(during, 94, 129), "The countdown pixel changed");
        require(!java.util.Arrays.equals(before, during), "The test did not render any burst pixels");
        decorations.clear();
        require(java.util.Arrays.equals(before, draw()), "Clearing effects left stale pixels or cleared the warning");
        System.out.println("10,000 repeated casts rendered at the eight-burst cap; hostile outline and countdown pixels remained intact.");
        Gdx.app.exit();
    }

    private byte[] draw() {
        framebuffer.begin();
        try {
            ScreenUtils.clear(.05f, .05f, .05f, 1);
            batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, 640, 360));
            decorations.draw(batch, assets.pixelEffects(), assets.room(), 10, 105, 105, false);
            warning.drawFill(batch, pixel, 10, 18, false, false);
            warning.drawCue(batch, pixel, 10, 18);
        } finally {
            framebuffer.end();
        }
        framebuffer.present(batch, new WorldViewport.Bounds(0, 0, 640, 360));
        return ScreenUtils.getFrameBufferPixels(0, 0, 640, 360, false);
    }

    private static int rgba(byte[] frame, int x, int y) {
        int p = (y * 640 + x) * 4;
        return (frame[p] & 255) << 24 | (frame[p + 1] & 255) << 16 | (frame[p + 2] & 255) << 8 | frame[p + 3] & 255;
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new IllegalStateException(message);
    }

    @Override public void dispose() {
        pixel.dispose();
        batch.dispose();
        framebuffer.dispose();
        assets.dispose();
    }
}

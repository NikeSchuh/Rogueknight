package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.content.ContentLoader;

import java.util.Arrays;

public final class VillagerKitCheck extends ApplicationAdapter {
    private static final int WIDTH = 384;
    private static final int HEIGHT = 152;
    private final String output;
    private GameAssets assets;
    private SpriteBatch batch;

    private VillagerKitCheck(String output) { this.output = output; }

    @Override public void create() {
        assets = new GameAssets(false, ContentLoader.loadBundled());
        batch = new SpriteBatch();
        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, WIDTH, HEIGHT));
    }

    @Override public void render() {
        if (!assets.update()) return;
        ScreenUtils.clear(.14f, .15f, .16f, 1f);
        var kit = assets.villagers();
        byte[] blank = ScreenUtils.getFrameBufferPixels(WIDTH - 32, 0, 32, 32, false);
        batch.begin();
        for (var outfit : VillagerSprites.Outfit.values()) {
            var actor = kit.performer(outfit);
            for (var facing : ActorFacing.values()) {
                for (int action = 0; action < 2; action++) {
                    actor.pose(facing, action == 1);
                    var initial = actor.sprite();
                    int tick = 0;
                    while (actor.sprite() == initial && ++tick <= 180) actor.tick(1);
                    require(actor.sprite() != initial, "Clip stopped on first frame: " + outfit + " " + facing);
                    var animated = actor.sprite();
                    while (actor.sprite() == animated && ++tick <= 360) actor.tick(1);
                    require(actor.sprite() == initial, "Clip failed to loop: " + outfit + " " + facing);
                    var sheet = initial.region().getTexture();
                    require(sheet.getMagFilter() == Texture.TextureFilter.Nearest
                        && sheet.getMinFilter() == Texture.TextureFilter.Nearest, "Filtering changes native pixels");
                    require(initial.pivotX() == 16 && initial.pivotY() == 4 && animated.pivotY() == 4,
                        "Foot pivot drift");
                    require(initial.region().isFlipX() == (facing == ActorFacing.EAST), "Mirroring mismatch");
                    batch.draw((action == 0 ? initial : animated).region(),
                        10 + outfit.ordinal() * 124 + action * 39, 4 + facing.ordinal() * 36);
                }
            }
        }
        batch.end();
        for (var outfit : VillagerSprites.Outfit.values()) {
            for (var facing : ActorFacing.values()) {
                int x = 10 + outfit.ordinal() * 124;
                int y = 4 + facing.ordinal() * 36;
                var idle = ScreenUtils.getFrameBufferPixels(x, y, 32, 32, false);
                var speech = ScreenUtils.getFrameBufferPixels(x + 39, y, 32, 32, false);
                require(!Arrays.equals(blank, idle) && !Arrays.equals(blank, speech), "Missing rendered pose");
                require(!Arrays.equals(idle, speech), "Speech should have a distinct pose");
            }
        }
        if (output != null) {
            var pixels = Pixmap.createFromFrameBuffer(0, 0, WIDTH, HEIGHT);
            var writer = new PixmapIO.PNG();
            try {
                writer.setFlipY(true);
                writer.write(Gdx.files.absolute(output), pixels);
            } catch (java.io.IOException error) {
                throw new IllegalStateException("Could not save framebuffer screenshot", error);
            } finally {
                writer.dispose();
                pixels.dispose();
            }
        }
        Gdx.app.log("T123", "Rendered all outfits, all facings and both clips at native scale");
        Gdx.app.exit();
    }

    @Override public void dispose() {
        if (batch != null) batch.dispose();
        if (assets != null) assets.dispose();
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException(reason);
    }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Villager Kit Check");
        config.setWindowedMode(WIDTH, HEIGHT);
        config.setInitialVisible(false);
        config.disableAudio(true);
        new Lwjgl3Application(new VillagerKitCheck(args.length == 0 ? null : args[0]), config);
    }
}

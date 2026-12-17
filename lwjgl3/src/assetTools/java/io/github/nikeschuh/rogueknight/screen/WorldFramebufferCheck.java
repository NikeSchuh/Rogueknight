package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.ScreenUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import io.github.nikeschuh.rogueknight.world.FogProfile;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.world.LightOcclusion;
import io.github.nikeschuh.rogueknight.world.PointLight;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.List;
import java.util.Map;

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
        if (step <= 1) {
            verifyLighting(bounds, bounds.width() / 640);
            verifyEmission(bounds, bounds.width() / 640);
            verifyFog(bounds, bounds.width() / 640);
        }
        if (++step < SIZES.length) {
            require(Gdx.graphics.setWindowedMode(SIZES[step][0], SIZES[step][1]), "Window resize failed");
        } else {
            Gdx.app.exit();
        }
    }

    private void verifyLighting(WorldViewport.Bounds bounds, int scale) {
        var lights = new WorldLighting();
        try {
            world.begin();
            try {
                ScreenUtils.clear(.60f, .60f, .60f, 1);
            } finally {
                world.end();
            }
            batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, 640, 360));
            var originalShader = batch.getShader();
            var emitters = List.of(new PointLight(200, 104, 96, 1, .25f, .05f, .5f),
                new PointLight(280, 104, 96, .05f, .32f, 1, .50f));
            lights.render(batch, LightOcclusion.prepare(emitters, List.of()), 0, 0);
            world.present(batch, bounds, lights);
            int warm = sample(bounds, scale, 200, 104);
            int cool = sample(bounds, scale, 280, 104);
            int overlap = sample(bounds, scale, 240, 104);
            int ambient = sample(bounds, scale, 240, 256);
            require(red(warm) > blue(warm) + 35, "Warm emitter did not favor red");
            require(blue(cool) > red(cool) + 35, "Cool emitter did not favor blue");
            require(red(overlap) > red(ambient) + 30 && blue(overlap) > blue(ambient) + 30,
                "Overlapping lights are not additive");
            require(red(ambient) >= 75 && red(ambient) <= 83 && blue(ambient) >= 88 && blue(ambient) <= 96,
                "Ambient darkness changed, or the light buffer is upside down");
            verifyPillar(bounds, scale, lights, emitters, ambient);
            require(batch.getShader() == originalShader, "World shader leaked into native UI drawing");

            var white = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            white.drawPixel(0, 0, 0xffffffff);
            var pixel = new Texture(white);
            white.dispose();
            try {
                batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0,
                    Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight()));
                batch.begin();
                batch.draw(pixel, 10, 10, 1, 1);
                batch.end();
                require(pixel(10, 10) == 0xffffffff, "Native UI sample was tinted by world lighting");
            } finally {
                pixel.dispose();
            }
        } finally {
            lights.dispose();
        }
    }

    private void verifyEmission(WorldViewport.Bounds bounds, int scale) {
        var lights = new WorldLighting();
        var white = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        white.drawPixel(0, 0, 0xffffffff);
        var pixel = new Texture(white);
        white.dispose();
        int[] maskHandles = new int[2];
        try {
            var projection = new Matrix4().setToOrtho2D(0, 0, 640, 360);
            var point = new Point(300.5, 110.5);
            var warning = new GroundWarningRenderer(new GroundFootprint.Circle(point, 12.5), point);
            var enemy = new Target(2, Faction.ENEMY, new Bounds(252, 98, 14, 12), new ResourcePool(20),
                new Defense(0, Map.of()), () -> false, ignored -> {});
            batch.setProjectionMatrix(projection);
            world.begin();
            try {
                ScreenUtils.clear(.30f, .30f, .30f, 1);
                warning.drawFill(batch, pixel, 20, 40, false, true);
                warning.drawCue(batch, pixel, 20, 40);
                CombatPreview.dummies(batch, pixel, List.of(enemy));
            } finally {
                world.end();
            }
            lights.render(batch, List.of(), 0, 0);
            world.present(batch, bounds, lights);
            int pointBase = sample(bounds, scale, 270, 120);
            int enemyBase = sample(bounds, scale, 252, 103);
            int warningBase = sample(bounds, scale, 288, 110);
            int darkKeyline = sample(bounds, scale, 287, 110);
            int cueBase = sample(bounds, scale, 292, 134);
            int untouched = sample(bounds, scale, 350, 110);
            batch.setProjectionMatrix(projection);
            lights.renderEmissive(batch, () -> {
                maskHandles[0] = GL30.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
                maskHandles[1] = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_FRAMEBUFFER,
                    GL30.GL_COLOR_ATTACHMENT0, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
                batch.begin();
                batch.setColor(1f, .25f, .10f, .20f);
                batch.draw(pixel, 240, 92, 100, 54);
                batch.setColor(1f, 1f, 1f, 1f);
                batch.draw(pixel, 240, 92, 100, 54);
                batch.draw(pixel, 240, 92, 100, 54);
                batch.setColor(1f, 1f, 1f, 1f);
                batch.end();
            }, () -> {
                CombatPreview.dummies(batch, pixel, List.of(enemy));
                warning.protectOutline(batch, pixel);
                warning.drawCue(batch, pixel, 20, 40);
            });
            world.present(batch, bounds, lights);
            int glow = sample(bounds, scale, 270, 120);
            int maxLift = Math.round((255 - red(pointBase)) * .28f);
            require(Math.abs(red(glow) - red(pointBase) - maxLift) <= 1 && red(glow) < 128,
                "Overlapping sources bypassed the emissions headroom limit");
            require(sample(bounds, scale, 252, 103) == enemyBase,
                "Bright overlapping emission erased the enemy's silhouette");
            require(sample(bounds, scale, 288, 110) == warningBase
                && sample(bounds, scale, 287, 110) == darkKeyline
                && red(warningBase) >= red(darkKeyline) + 80, "Reduced Flashes warning outline lost contrast");
            require(sample(bounds, scale, 292, 134) == cueBase,
                "Bright overlapping emission changed the warning countdown");
            require(sample(bounds, scale, 350, 110) == untouched, "Unmarked ground received emission");

            // Next frame, the mask clears out old flashes even if no source writes.
            batch.setProjectionMatrix(projection);
            lights.renderEmissive(batch, () -> {}, () -> {});
            world.present(batch, bounds, lights);
            require(sample(bounds, scale, 270, 120) == pointBase, "Expired sparks left residual emission");
        } finally {
            pixel.dispose();
            lights.dispose();
        }
        require(maskHandles[0] != 0 && !GL30.glIsFramebuffer(maskHandles[0])
            && maskHandles[1] != 0 && !Gdx.gl.glIsTexture(maskHandles[1]), "Emissive GL resources leaked");
    }

    private void verifyFog(WorldViewport.Bounds bounds, int scale) {
        var lights = new WorldLighting();
        var white = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        white.drawPixel(0, 0, 0xffffffff);
        var pixel = new Texture(white);
        white.dispose();
        int fogTexture;
        try {
            var projection = new Matrix4().setToOrtho2D(0, 0, 640, 360);
            var point = new Point(146.5, 96.5);
            var warning = new GroundWarningRenderer(new GroundFootprint.Circle(point, 11.5), point);
            batch.setProjectionMatrix(projection);
            world.begin();
            try {
                ScreenUtils.clear(.28f, .28f, .28f, 1);
                warning.drawFill(batch, pixel, 20, 40, false, true);
                warning.drawCue(batch, pixel, 20, 40);
            } finally {
                world.end();
            }
            lights.render(batch, List.of(), 0, 0);
            world.present(batch, bounds, lights);
            int background = sample(bounds, scale, 125, 97);
            int fill = sample(bounds, scale, 145, 97);
            int outline = sample(bounds, scale, 135, 96);
            int cue = sample(bounds, scale, 141, 119);

            var greenTint = new FogProfile(0x94b899, .56f);
            batch.setProjectionMatrix(projection);
            lights.renderEmissive(batch, () -> {}, () -> {}, () -> {
                warning.protectFog(batch, pixel);
                warning.drawCue(batch, pixel, 20, 40);
            });
            lights.renderFog(batch, pixel, greenTint, true, 0, 0, 640, 360, 590, 330);
            world.present(batch, bounds, lights);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE3);
            try {
                fogTexture = GL11.glGetInteger(GL20.GL_TEXTURE_BINDING_2D);
                require(fogTexture != 0 && GL11.glGetTexLevelParameteri(GL20.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) == 160
                    && GL11.glGetTexLevelParameteri(GL20.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) == 90,
                    "Atmospheric fog is not rasterized at 160×90");
            } finally {
                Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
            }
            int offEdge = sample(bounds, scale, 0, 97);
            int thinEdge = sample(bounds, scale, 13, 97);
            int thickEdge = sample(bounds, scale, 27, 97);
            int greenFog = sample(bounds, scale, 125, 97);
            require(offEdge == background && red(thinEdge) > red(background) && red(thickEdge) > red(thinEdge)
                && red(greenFog) > red(thickEdge) && green(greenFog) > red(greenFog) + 10,
                "Atmosphere did not tint the floor or soften toward the room edge");
            require(sample(bounds, scale, 145, 97) == fill && sample(bounds, scale, 135, 96) == outline
                && sample(bounds, scale, 141, 119) == cue, "Fog tinted a hazard footprint, outline, or countdown");

            int hudX = bounds.x() + 125 * scale, hudY = bounds.y() + 97 * scale;
            batch.begin();
            batch.draw(pixel, hudX, hudY, 1, 1);
            batch.end();
            require(pixel(hudX, hudY) == 0xffffffff, "Fog tinted the native HUD over an active bank");

            batch.setProjectionMatrix(projection);
            lights.renderFog(batch, pixel, greenTint, false, 0, 0, 640, 360, 590, 330);
            world.present(batch, bounds, lights);
            require(sample(bounds, scale, 125, 97) == background, "Disabled fog left stale density in the composite");

            batch.setProjectionMatrix(projection);
            lights.renderEmissive(batch, () -> {}, () -> {});
            lights.renderFog(batch, pixel, new FogProfile(0x687ac3, .56f), true, 0, 0, 640, 360, 590, 330);
            world.present(batch, bounds, lights);
            int blueFog = sample(bounds, scale, 125, 97);
            require(blue(blueFog) > blue(greenFog) + 10 && green(blueFog) < green(greenFog) - 10,
                "Re-enabled fog did not switch biome tint");
            require(sample(bounds, scale, 145, 97) != fill, "Old hazard fog protection survived an empty frame");
        } finally {
            pixel.dispose();
            lights.dispose();
        }
        require(!Gdx.gl.glIsTexture(fogTexture), "Fog color target leaked");
    }

    private void verifyPillar(WorldViewport.Bounds bounds, int scale, WorldLighting lights,
                              List<PointLight> emitters, int ambient) {
        var pillar = List.of(new RoomMap.Box(220, 96, 10, 16));
        var warmOnly = LightOcclusion.prepare(List.of(emitters.get(0)), pillar);
        var twoLights = LightOcclusion.prepare(emitters, pillar);
        int[] previous = null;
        for (int[] camera : new int[][]{{0, 0}, {36, -11}, {-24, 17}}) {
            int left = camera[0], bottom = camera[1];
            var projection = new Matrix4().setToOrtho2D(left, bottom, 640, 360);
            batch.setProjectionMatrix(projection);
            lights.render(batch, warmOnly, left, bottom);
            world.present(batch, bounds, lights);
            int behind = sample(bounds, scale, 244 - left, 104 - bottom);
            int beside = sample(bounds, scale, 244 - left, 133 - bottom);
            require(behind == ambient, "Pillar leaked light into its shadow");
            require(red(beside) > red(ambient) + 30, "The pillar masked the floor outside its shadow");

            batch.setProjectionMatrix(projection);
            lights.render(batch, twoLights, left, bottom);
            world.present(batch, bounds, lights);
            int filledFromOtherSide = sample(bounds, scale, 244 - left, 104 - bottom);
            require(blue(filledFromOtherSide) > blue(ambient) + 40
                && red(filledFromOtherSide) <= red(ambient) + 5, "Pillar shadow incorrectly blocked the second light");
            if (previous != null) {
                require(behind == previous[0] && beside == previous[1] && filledFromOtherSide == previous[2],
                    "World-space shadow shifted with the camera");
            }
            previous = new int[]{behind, beside, filledFromOtherSide};
        }
        require(!Gdx.gl.glIsEnabled(GL20.GL_STENCIL_TEST), "World stencil mask leaked into the UI");
    }

    private static int sample(WorldViewport.Bounds bounds, int scale, int x, int y) {
        return pixel(bounds.x() + scale * x, bounds.y() + scale * y);
    }

    private static int red(int rgba) { return rgba >>> 24; }
    private static int green(int rgba) { return rgba >>> 16 & 255; }
    private static int blue(int rgba) { return rgba >>> 8 & 255; }

    @Override public void dispose() {
        world.dispose();
        batch.dispose();
        require(!GL30.glIsFramebuffer(framebuffer) && !Gdx.gl.glIsTexture(color), "World GL resources leaked");
        Gdx.app.log("Framebuffer", "Verified 640×360 rendering, upright nearest presentation, two resizes, and GL disposal.");
        Gdx.app.log("Lighting", "Verified additive color, fixed pillar shadow through camera shifts, independent emitters, and untinted UI at 2× and 1×.");
        Gdx.app.log("Emission", "Verified the brightness cap, ambient-only reduced-flashes warning contrast, silhouette/cue protection, mask clearing, and GL disposal.");
        Gdx.app.log("Fog", "Verified 160×90 density, soft edge, biome tints, exact marker and UI preservation, bypass, and disposal.");
    }

    private static int pixel(int x, int y) {
        byte[] rgba = ScreenUtils.getFrameBufferPixels(x, y, 1, 1, false);
        return (rgba[0] & 255) << 24 | (rgba[1] & 255) << 16 | (rgba[2] & 255) << 8 | (rgba[3] & 255);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}

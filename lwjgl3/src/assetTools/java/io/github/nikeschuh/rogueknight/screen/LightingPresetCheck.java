package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.world.LightingPresets;

import java.util.List;
import java.util.Map;

/** Checks the actual optional world shader and real Rowan sprite against a dark live-combat proxy. */
public final class LightingPresetCheck extends ApplicationAdapter {
    private static final String[] PRESETS = {"indoor-amber", "cool-moonlight", "green-woodland-shade"};
    private static final int WIDTH = WorldViewport.WIDTH, HEIGHT = WorldViewport.HEIGHT;
    private static final int ROWAN_X = 258, ROWAN_Y = 164, ENEMY_X = 352, ENEMY_Y = 169;
    private final Matrix4 projection = new Matrix4().setToOrtho2D(0, 0, WIDTH, HEIGHT);
    private WorldFramebuffer framebuffer;
    private WorldLighting lighting;
    private Texture rowan;
    private Texture pixel;
    private SpriteBatch batch;
    private boolean checked;

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Lighting Preset Verification");
        config.setWindowedMode(WIDTH, HEIGHT);
        config.setHdpiMode(HdpiMode.Pixels);
        config.disableAudio(true);
        new Lwjgl3Application(new LightingPresetCheck(), config);
    }

    @Override public void create() {
        framebuffer = new WorldFramebuffer();
        lighting = new WorldLighting();
        rowan = new Texture(Gdx.files.internal("sprites/actors/rowan-idle.png"));
        batch = new SpriteBatch();
        var bitmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        try {
            bitmap.drawPixel(0, 0, 0xffffffff);
            pixel = new Texture(bitmap);
        } finally {
            bitmap.dispose();
        }
    }

    @Override public void render() {
        if (checked) return;
        checked = true;
        var guard = new Target(100, Faction.ENEMY, new Bounds(ENEMY_X, ENEMY_Y, 14, 12),
            new ResourcePool(8), new Defense(0, Map.of()));
        var idle = new TextureRegion(rowan, 0, 0, 32, 32);
        var library = LightingPresets.authored();
        for (String preset : PRESETS) {
            framebuffer.begin();
            try {
                ScreenUtils.clear(.51f, .51f, .51f, 1f);
                batch.setProjectionMatrix(projection);
                batch.begin();
                batch.draw(idle, ROWAN_X, ROWAN_Y);
                batch.end();
                CombatPreview.dummies(batch, pixel, List.of(guard));
            } finally {
                framebuffer.end();
            }
            lighting.ambient(library.require(new ContentId("rogueknight:lighting/" + preset)));
            lighting.render(batch, List.of(), 0, 0);
            framebuffer.present(batch, new WorldViewport.Bounds(0, 0, WIDTH, HEIGHT), lighting);
            byte[] image = ScreenUtils.getFrameBufferPixels(0, 0, WIDTH, HEIGHT, false);
            var floor = rgb(image, 240, 178);
            int r = floor[0], g = floor[1], b = floor[2];
            require(switch (preset) {
                case "indoor-amber" -> r > g + 9 && g > b + 9;
                case "cool-moonlight" -> b > g + 13 && g > r + 8;
                default -> g > r + 14 && g > b + 13;
            }, preset + " lacks its intended hue in the runtime composite");

            double floorLuma = luma(floor);
            int rowanSilhouette = 0;
            double darkest = floorLuma;
            for (int y = ROWAN_Y; y < ROWAN_Y + 32; y++) {
                for (int x = ROWAN_X; x < ROWAN_X + 32; x++) {
                    double luma = luma(rgb(image, x, y));
                    if (floorLuma - luma >= 18) rowanSilhouette++;
                    darkest = Math.min(darkest, luma);
                }
            }
            double enemyLuma = luma(rgb(image, ENEMY_X + 1, ENEMY_Y + 4));
            require(rowanSilhouette >= 65 && floorLuma - darkest >= 26,
                preset + " loses Rowan's dark silhouette against the floor");
            require(floorLuma - enemyLuma >= 20, preset + " loses the dark enemy outline against the floor");
            System.out.printf("%s floor RGB=%d/%d/%d, Rowan contrast %.1f (%d pixels), enemy contrast %.1f%n",
                preset, r, g, b, floorLuma - darkest, rowanSilhouette, floorLuma - enemyLuma);
        }
        Gdx.app.exit();
    }

    @Override public void dispose() {
        WorldEffects.disposeAll(batch, pixel, rowan, lighting, framebuffer);
    }

    private static int[] rgb(byte[] image, int x, int y) {
        int base = (x + y * WIDTH) * 4;
        return new int[]{image[base] & 255, image[base + 1] & 255, image[base + 2] & 255};
    }

    private static double luma(int[] rgb) { return .2126 * rgb[0] + .7152 * rgb[1] + .0722 * rgb[2]; }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}

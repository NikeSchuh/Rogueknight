package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Real OpenGL readback of registered armor icons at exactly one screen pixel per texel. */
public final class ArmorIconCheck extends ApplicationAdapter {
    private static final int WIDTH = 154, HEIGHT = 82;
    private GameAssets assets;
    private SpriteBatch batch;
    private final String output;

    private ArmorIconCheck(String output) { this.output = output; }

    @Override public void create() {
        assets = new GameAssets(false, ContentLoader.loadBundled());
        batch = new SpriteBatch();
        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, WIDTH, HEIGHT));
    }

    @Override public void render() {
        if (!assets.update()) return;
        ScreenUtils.clear(.105f, .09f, .12f, 1f);
        var skin = assets.uiSkin();
        var backdrop = ScreenUtils.getFrameBufferPixels(0, 0, 16, 16, false);
        var parts = ArmorIcons.Part.values();
        var categories = List.of(ItemProperties.Slot.HEAD, ItemProperties.Slot.CHEST,
            ItemProperties.Slot.LEGS, ItemProperties.Slot.FEET);
        batch.begin();
        for (var material : ArmorIcons.Material.values()) for (var part : parts) {
            var id = ArmorIcons.templateId(material, part);
            var fixture = new ItemInstance(new UUID(material.ordinal(), part.ordinal()), id,
                new ItemProperties(id.value(), ItemProperties.Rarity.COMMON, 1, categories.get(part.ordinal()),
                    Map.of(), Optional.empty()));
            String key = ArmorIcons.forItem(fixture);
            require(ArmorIcons.key(material, part).equals(key), "Wrong stable inventory lookup for " + id);
            var icon = (TextureRegionDrawable) skin.getDrawable(key);
            var texture = icon.getRegion().getTexture();
            require(texture.getMinFilter() == Texture.TextureFilter.Nearest
                && texture.getMagFilter() == Texture.TextureFilter.Nearest, "Filtered icon " + key);
            int x = 15 + part.ordinal() * 36;
            int y = 49 - material.ordinal() * 34;
            skin.getDrawable("ability-socket").draw(batch, x - 5, y - 5, 26, 26);
            icon.draw(batch, x, y, 16, 16);
        }
        batch.end();
        var seen = new ArrayList<byte[]>();
        for (var material : ArmorIcons.Material.values()) for (var part : parts) {
            var tile = ScreenUtils.getFrameBufferPixels(15 + part.ordinal() * 36,
                49 - material.ordinal() * 34, 16, 16, false);
            require(!Arrays.equals(tile, backdrop), "Empty native render");
            require(seen.stream().noneMatch(previous -> Arrays.equals(previous, tile)), "Duplicate icon render");
            seen.add(tile);
        }
        if (output != null) {
            var pixels = Pixmap.createFromFrameBuffer(0, 0, WIDTH, HEIGHT);
            var writer = new PixmapIO.PNG();
            try {
                writer.setFlipY(true);
                writer.write(Gdx.files.absolute(output), pixels);
            } catch (java.io.IOException error) {
                throw new IllegalStateException("Could not save icon screenshot", error);
            } finally { writer.dispose(); pixels.dispose(); }
        }
        Gdx.app.log("T170", "Rendered all eight distinct iron and leather silhouettes with the production skin and 16 px sampling.");
        Gdx.app.exit();
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException(reason);
    }

    @Override public void dispose() {
        if (batch != null) batch.dispose();
        if (assets != null) assets.dispose();
    }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Armor Icons");
        config.setWindowedMode(WIDTH, HEIGHT);
        config.setInitialVisible(false);
        config.disableAudio(true);
        new Lwjgl3Application(new ArmorIconCheck(args.length == 0 ? null : args[0]), config);
    }
}

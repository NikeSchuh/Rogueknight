package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/** Adds the original ironwork sprites to the game-lifetime Scene2D skin. */
final class IronworkSkin {
    private static final String DIRECTORY = "ui/ironwork/";

    private IronworkSkin() {}

    static void install(Skin skin) {
        var metadata = new JsonReader().parse(Gdx.files.classpath(DIRECTORY + "hud-kit.json"));
        if (metadata.getInt("version") != 1 || !"nearest".equals(metadata.getString("filter"))) {
            throw new IllegalArgumentException(DIRECTORY + "hud-kit.json uses an unsupported format");
        }
        var assets = metadata.get("assets");
        for (String name : new String[]{"portrait-bezel", "portrait", "ability-socket", "sword", "dodge", "flask"}) {
            var data = assets.get(name);
            var texture = load(skin, name, data.getInt("width"), data.getInt("height"));
            skin.add(name, new TextureRegionDrawable(new TextureRegion(texture)), Drawable.class);
        }
        patch(skin, assets, "resource-frame", 0, 0);
        patch(skin, assets, "tooltip", 12, 8);
    }

    private static void patch(Skin skin, JsonValue assets, String name, int paddingX, int paddingY) {
        var data = assets.get(name);
        var split = data.get("splits");
        var patch = new NinePatch(load(skin, name, data.getInt("width"), data.getInt("height")),
            split.getInt("left"), split.getInt("right"), split.getInt("top"), split.getInt("bottom"));
        patch.setPadding(paddingX, paddingX, paddingY, paddingY);
        skin.add(name, new NinePatchDrawable(patch), Drawable.class);
    }

    private static Texture load(Skin skin, String name, int width, int height) {
        var texture = new Texture(Gdx.files.classpath(DIRECTORY + name + ".png"));
        if (texture.getWidth() != width || texture.getHeight() != height) {
            texture.dispose();
            throw new IllegalArgumentException(DIRECTORY + name + ".png must be " + width + "x" + height);
        }
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        skin.add(name, texture, Texture.class);
        return texture;
    }
}

package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;

/** Game-lifetime Scene2D style resources. Create and dispose on the render thread. */
public final class RogueSkin {
    private RogueSkin() {}

    public static Skin create() {
        var skin = new Skin();
        try {
            var small = font("hud-small");
            skin.add("small", small, BitmapFont.class);
            var value = font("hud-value");
            skin.add("value", value, BitmapFont.class);
            var ivory = Color.valueOf("F6EBD8");
            skin.add("ivory", ivory, Color.class);
            skin.add("default", new Label.LabelStyle(small, new Color(ivory)), Label.LabelStyle.class);
            skin.add("value", new Label.LabelStyle(value, new Color(ivory)), Label.LabelStyle.class);

            frame(skin, "menu-scrim", 0x141116ed, 0x674f3ad0);
            var panel = frame(skin, "panel", 0x191719ff, 0x5c4a3eff);
            var hover = frame(skin, "hover", 0x292321ff, 0xab7849ff);
            var down = frame(skin, "down", 0x382a22ff, 0xd49d62ff);
            var disabled = frame(skin, "disabled", 0x191719ff, 0x3e3735ff);
            var button = new TextButton.TextButtonStyle(panel, down, null, small);
            button.over = hover;
            button.focused = hover;
            button.disabled = disabled;
            button.fontColor = new Color(ivory);
            button.disabledFontColor = Color.valueOf("A49A8B");
            skin.add("default", button, TextButton.TextButtonStyle.class);
            IronworkSkin.install(skin);
            return skin;
        } catch (RuntimeException error) {
            skin.dispose();
            throw error;
        }
    }

    private static BitmapFont font(String name) {
        var font = new BitmapFont(Gdx.files.classpath("ui/" + name + ".fnt"));
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        font.setUseIntegerPositions(true);
        return font;
    }

    private static Drawable frame(Skin skin, String name, int fill, int edge) {
        var pixels = new Pixmap(7, 7, Pixmap.Format.RGBA8888);
        try {
            pixels.setColor(edge);
            pixels.fill();
            pixels.setColor(fill);
            pixels.fillRectangle(1, 1, 5, 5);
            var texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            skin.add(name, texture, Texture.class);
            var patch = new NinePatch(texture, 2, 2, 2, 2);
            patch.setPadding(12, 12, 7, 7);
            var result = new NinePatchDrawable(patch);
            skin.add(name, result, Drawable.class);
            return result;
        } finally {
            pixels.dispose();
        }
    }
}

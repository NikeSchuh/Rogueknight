package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import java.util.EnumMap;

public final class AbilityIcons {
    public static final int SIZE = 16;
    private static final String DIR = "ui/abilities/";
    private final EnumMap<Ability, Texture> icons = new EnumMap<>(Ability.class);

    static String path(Ability ability) {
        return DIR + switch (ability) {
            case SWORD -> "sword";
            case LONG_BOW -> "bow";
            case SACRED_BOLT -> "bolt";
            case SPRING_SNARE -> "snare";
            case DODGE -> "dodge";
            case FLASK -> "flask";
            case EMPTY -> throw new IllegalArgumentException("Empty has no icon");
        } + ".png";
    }
    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        for (var ability : Ability.values()) if (ability != Ability.EMPTY) manager.load(path(ability), Texture.class, nearest);
    }
    AbilityIcons(AssetManager manager) {
        for (var ability : Ability.values()) {
            if (ability == Ability.EMPTY) continue;
            var icon = manager.get(path(ability), Texture.class);
            if (icon.getWidth() != SIZE || icon.getHeight() != SIZE) {
                throw new IllegalArgumentException(path(ability) + " is not a 16 px icon");
            }
            icons.put(ability, icon);
        }
    }
    public void draw(SpriteBatch batch, Ability ability, int x, int y) {
        var icon = icons.get(ability);
        if (icon != null) batch.draw(icon, x, y, SIZE, SIZE);
    }
}

package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemInstance;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Slot;

import java.util.Locale;
import java.util.Objects;

/** Native 16 px equipment art, addressed by material and armor category. */
public final class ArmorIcons {
    public static final int SIZE = 16;

    public enum Material { IRON, LEATHER }

    public enum Part {
        HELMET(Slot.HEAD), CHEST(Slot.CHEST), LEGGINGS(Slot.LEGS), BOOTS(Slot.FEET);
        private final Slot category;
        Part(Slot category) { this.category = category; }
    }

    private ArmorIcons() {}

    private static String stem(Material material, Part part) {
        return material.name().toLowerCase(Locale.ROOT) + "-" + part.name().toLowerCase(Locale.ROOT);
    }

    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        for (var material : Material.values()) for (var part : Part.values()) {
            manager.load("ui/armor/" + stem(material, part) + ".png", Texture.class, nearest);
        }
    }

    static void register(AssetManager manager, Skin skin) {
        for (var material : Material.values()) for (var part : Part.values()) {
            String path = "ui/armor/" + stem(material, part) + ".png";
            var texture = manager.get(path, Texture.class);
            if (texture.getWidth() != SIZE || texture.getHeight() != SIZE) {
                throw new IllegalArgumentException(path + ": expected 16×16 armor icon");
            }
            skin.add(key(material, part), new TextureRegionDrawable(new TextureRegion(texture)), Drawable.class);
        }
    }

    public static String key(Material material, Part part) { return "armor/" + stem(material, part); }

    /** Stable references for matching item templates; no item stats or drop tables are implied. */
    public static ContentId templateId(Material material, Part part) {
        return new ContentId("rogueknight:item/" + stem(material, part));
    }

    public static String forItem(ItemInstance item) {
        if (item == null) return null;
        for (var part : Part.values()) {
            if (part.category != item.properties().slot()) continue;
            for (var material : Material.values()) {
                if (Objects.equals(item.templateId(), templateId(material, part))) return key(material, part);
            }
        }
        return null;
    }

    /** A faint icon on an empty armor slot identifies its category, not an equipped item. */
    public static String emptySlot(Slot category) {
        for (var part : Part.values()) if (part.category == category) return key(Material.IRON, part);
        return null;
    }
}

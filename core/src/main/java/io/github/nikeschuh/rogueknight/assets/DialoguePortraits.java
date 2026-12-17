package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.List;
import java.util.Set;

/** Native 64 px talking portraits, owned by the shared AssetManager. */
public final class DialoguePortraits {
    private static final String DIRECTORY = "ui/portraits/";
    private static final String PREFIX = "speaking-portrait/";
    private static final List<String> NAMES = List.of("rowan-calm", "rowan-worried", "elin-warm", "elin-alert");
    private static final Set<String> WORRIED = Set.of("waking", "ember", "pause", "choose");
    private static final Set<String> ALERT = Set.of("ask", "confide-elin", "bell-elin");

    private DialoguePortraits() {}

    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        for (String name : NAMES) manager.load(DIRECTORY + name + ".png", Texture.class, nearest);
    }

    static void register(AssetManager manager, Skin skin) {
        for (String name : NAMES) {
            var texture = manager.get(DIRECTORY + name + ".png", Texture.class);
            if (texture.getWidth() != 64 || texture.getHeight() != 64) {
                throw new IllegalArgumentException("Expected 64 px speaking portrait: " + name);
            }
            skin.add(PREFIX + name, new TextureRegionDrawable(new TextureRegion(texture)), Drawable.class);
        }
    }

    public static String key(ContentId speaker, ContentId node) {
        if (speaker == null) return null;
        String tail = "";
        if (node != null && node.value().startsWith("rogueknight:dialogue/bedside/")) {
            tail = node.value().substring(node.value().lastIndexOf('/') + 1);
        }
        if ("rogueknight:speaker/rowan".equals(speaker.value())) {
            return PREFIX + (WORRIED.contains(tail) ? "rowan-worried" : "rowan-calm");
        }
        if ("rogueknight:speaker/elin".equals(speaker.value())) {
            boolean planning = node != null && node.value().equals("rogueknight:dialogue/morning/choose");
            return PREFIX + (ALERT.contains(tail) || planning ? "elin-alert" : "elin-warm");
        }
        return null;
    }
}

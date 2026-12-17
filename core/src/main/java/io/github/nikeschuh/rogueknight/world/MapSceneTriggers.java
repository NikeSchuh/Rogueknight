package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Optional Tiled object layer of named rectangle scenes, fired when Rowan's feet enter. */
public final class MapSceneTriggers {
    public static final String LAYER = "scene-triggers";

    public sealed interface Scene permits Dialogue, Cutscene {}
    public record Dialogue(ContentId node) implements Scene {
        public Dialogue { Objects.requireNonNull(node); }
    }

    /** Relative classpath name without the fixed cinematics/ prefix or .json suffix. */
    public record Cutscene(String file) implements Scene {
        public Cutscene {
            if (file == null || !file.matches("[a-z][a-z0-9_-]*(/[a-z][a-z0-9_-]*)*")) {
                throw new IllegalArgumentException("Expected a relative cutscene name such as hearth-fixture");
            }
        }
        public String resource() { return "cinematics/" + file + ".json"; }
    }

    public record Trigger(String name, ContentId receipt, double x, double y, double width, double height, Scene scene) {
        public Trigger {
            if (name == null || !name.matches("[a-z][a-z0-9_-]*")) {
                throw new IllegalArgumentException("Scene trigger names must be stable lower-case IDs");
            }
            Objects.requireNonNull(receipt);
            Objects.requireNonNull(scene);
            if (!Double.isFinite(x) || !Double.isFinite(y)
                || !Double.isFinite(x + width) || !Double.isFinite(y + height) || !(width > 0) || !(height > 0)) {
                throw new IllegalArgumentException("Scene trigger requires a finite rectangle with a positive area");
            }
        }

        public boolean contains(double footX, double footY) {
            return footX >= x && footX < x + width && footY >= y && footY < y + height;
        }
    }

    private MapSceneTriggers() {}

    public static List<Trigger> read(String source, ContentId room, TiledMap map) {
        var layer = map.getLayers().get(LAYER);
        if (layer == null) return List.of();
        if (layer instanceof TiledMapTileLayer) throw new IllegalArgumentException(source + ": " + LAYER + " must be an object layer");
        var result = new ArrayList<Trigger>();
        var names = new HashSet<String>();
        for (var object : layer.getObjects()) {
            String name = object.getName();
            try {
                if (!(object instanceof RectangleMapObject box)) {
                    throw new IllegalArgumentException("Expected a rectangle");
                }
                if (!names.add(name)) throw new IllegalArgumentException("Duplicate trigger name");
                Object dialogue = object.getProperties().get("dialogueNode");
                Object cutscene = object.getProperties().get("cutscene");
                Scene scene;
                if (dialogue instanceof String node && cutscene == null) scene = new Dialogue(new ContentId(node));
                else if (cutscene instanceof String file && dialogue == null) scene = new Cutscene(file);
                else throw new IllegalArgumentException("Expected exactly one text property: dialogueNode or cutscene");
                var rectangle = box.getRectangle();
                result.add(new Trigger(name, receipt(room, name),
                    rectangle.x, rectangle.y, rectangle.width, rectangle.height, scene));
            } catch (RuntimeException error) {
                throw new IllegalArgumentException(source + ": " + LAYER + " object '" + name + "': " + error.getMessage(), error);
            }
        }
        return List.copyOf(result);
    }

    private static ContentId receipt(ContentId room, String name) {
        var value = room.value();
        int separator = value.indexOf(':');
        return new ContentId(value.substring(0, separator) + ":flag/map-scene/" + value.substring(separator + 1) + "/" + name);
    }
}

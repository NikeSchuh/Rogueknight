package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;

/** Static Tiled light markers; gameplay can supply additional PointLights to the same pass. */
public final class RoomLights {
    public record Source(String id, PointLight light, boolean spellWisp) {}

    private RoomLights() {}

    static List<Source> read(String file, TiledMap map) {
        var layer = map.getLayers().get("lights");
        if (layer == null) return List.of();
        var lights = new ArrayList<Source>();
        var ids = new HashSet<String>();
        for (var object : layer.getObjects()) {
            String id = object.getName();
            try {
                if (id == null || id.isBlank() || !ids.add(id) || !(object instanceof RectangleMapObject rectangle)) {
                    throw new IllegalArgumentException("Lights must be uniquely named rectangles");
                }
                var properties = object.getProperties();
                var box = rectangle.getRectangle();
                Object rawTint = properties.get("tint");
                if (!(rawTint instanceof String tint) || !tint.matches("[0-9a-fA-F]{6}")) {
                    throw new IllegalArgumentException("Expected six-digit RGB tint");
                }
                int rgb = Integer.parseInt(tint, 16);
                lights.add(new Source(id, new PointLight(box.x + box.width / 2, box.y + box.height / 2,
                    number(properties.get("radius")), (rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f,
                    (rgb & 255) / 255f, number(properties.get("intensity"))), Boolean.TRUE.equals(properties.get("spellWisp"))));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(file + ": invalid light '" + id + "': " + ex.getMessage(), ex);
            }
        }
        return List.copyOf(lights);
    }

    private static float number(Object raw) {
        if (raw instanceof Number n) return n.floatValue();
        throw new IllegalArgumentException("Expected a numeric radius and intensity");
    }
}

package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapProperties;
import com.badlogic.gdx.utils.JsonReader;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class LightingPresetsTest {
    @Test void authoredPalettesStayDistinctAndRoomSelectionIsExplicit() {
        var ambient = LightingPresets.authored();
        var props = new MapProperties();
        assertSame(LightingPresets.DEFAULT, ambient.select("test-room", props));
        var amber = ambient.require(id("indoor-amber"));
        var moon = ambient.require(id("cool-moonlight"));
        var wood = ambient.require(id("green-woodland-shade"));
        assertTrue(amber.red() > amber.green() && amber.green() > amber.blue());
        assertTrue(moon.blue() > moon.green() && moon.green() > moon.red());
        assertTrue(wood.green() > Math.max(wood.red(), wood.blue()));
        props.put(LightingPresets.ROOM_PROPERTY, id("cool-moonlight").toString());
        assertSame(moon, ambient.select("test-room", props));
        props.put(LightingPresets.ROOM_PROPERTY, id("missing").toString());
        var missing = assertThrows(IllegalArgumentException.class, () -> ambient.select("test-room", props));
        assertTrue(missing.getMessage().contains("test-room") && missing.getMessage().contains("missing"));
    }

    @Test void duplicateMalformedAndOutOfBoundsPresetsAreRejected() {
        var valid = "{\"id\":\"rogueknight:lighting/test\",\"ambient\":[0.5,0.6,0.7]}";
        rejects("[" + valid + "," + valid + "]", "Duplicate");
        rejects("[{\"id\":\"not_a_namespaced_id\",\"ambient\":[0.5,0.6,0.7]}]", "namespaced");
        rejects("[{\"id\":\"rogueknight:lighting/test\",\"ambient\":[0.5,0.6,1.1]}]", "[0,1]");
        rejects("[{\"id\":\"rogueknight:lighting/test\",\"ambient\":[0.5,\"0.6\",0.7]}]", "numeric");
        rejects("[{\"id\":\"rogueknight:lighting/test\",\"ambient\":[0.5,0.6]}]", "ambient");
    }

    private static ContentId id(String name) { return new ContentId("rogueknight:lighting/" + name); }

    private static void rejects(String json, String clue) {
        var error = assertThrows(IllegalArgumentException.class,
            () -> LightingPresets.read("fixture", new JsonReader().parse(json)));
        assertTrue(error.getMessage().contains("fixture") && error.getMessage().contains(clue), error.getMessage());
    }
}

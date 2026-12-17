package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.EllipseMapObject;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.badlogic.gdx.Input.Keys;
import static io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import static io.github.nikeschuh.rogueknight.input.ActionInput.Focus;
import static io.github.nikeschuh.rogueknight.world.SceneTriggerController.Exit;
import static org.junit.jupiter.api.Assertions.*;

final class MapSceneTriggersTest {
    private static final ContentId ROOM = new ContentId("rogueknight:room/courtyard");

    @Test void parsesBothKindsAndScopesPersistentReceiptsToTheRoom() {
        var map = new TiledMap();
        assertTrue(MapSceneTriggers.read("fixture.tmx", ROOM, map).isEmpty());
        var layer = layer(map);
        add(layer, "speech", 10, "dialogueNode", "rogueknight:dialogue/hearth/ask");
        add(layer, "movie", 40, "cutscene", "chapter/hearth");
        var markers = MapSceneTriggers.read("fixture.tmx", ROOM, map);
        assertEquals(new ContentId("rogueknight:dialogue/hearth/ask"),
            ((MapSceneTriggers.Dialogue) markers.get(0).scene()).node());
        assertEquals("cinematics/chapter/hearth.json", ((MapSceneTriggers.Cutscene) markers.get(1).scene()).resource());
        assertEquals(new ContentId("rogueknight:flag/map-scene/room/courtyard/speech"), markers.get(0).receipt());
        assertNotEquals(markers.get(0).receipt(),
            MapSceneTriggers.read("other.tmx", new ContentId("rogueknight:room/other"), map).get(0).receipt());
        assertTrue(markers.get(0).contains(10, 4));
        assertFalse(markers.get(0).contains(20, 4));
    }

    @Test void malformedTiledMarkersIdentifyTheRoomAndObject() {
        var map = new TiledMap();
        var layer = layer(map);
        var bad = add(layer, "bad-scene", 10, "dialogueNode", "rogueknight:dialogue/hearth/ask");
        bad.getProperties().put("cutscene", "hearth");
        var ambiguous = assertThrows(IllegalArgumentException.class, () -> MapSceneTriggers.read("bad.tmx", ROOM, map));
        assertTrue(ambiguous.getMessage().contains("bad.tmx: scene-triggers object 'bad-scene'"));
        assertTrue(ambiguous.getMessage().contains("exactly one"));
        bad.getProperties().remove("dialogueNode");
        bad.getProperties().put("cutscene", "../secret");
        assertThrows(IllegalArgumentException.class, () -> MapSceneTriggers.read("bad.tmx", ROOM, map));
        layer.getObjects().remove(bad);
        var ellipse = new EllipseMapObject();
        ellipse.setName("oval");
        layer.getObjects().add(ellipse);
        assertTrue(assertThrows(IllegalArgumentException.class,
            () -> MapSceneTriggers.read("bad.tmx", ROOM, map)).getMessage().contains("Expected a rectangle"));
    }

    @Test void completeAndSkipPersistOnRoundTripWithoutPausingOrTakingFocusAgain() {
        var start = SaveSlots.newRun(428L, ROOM, 100, 50);
        var progress = new RunProgress(start);
        var triggers = pair();
        var router = new SceneTriggerController();
        router.enterRoom(triggers);
        var released = new ArrayList<String>();
        assertTrue(router.poll(0, 0, progress).isEmpty());
        var speech = router.poll(10, 4, progress).orElseThrow();
        assertTrue(router.poll(40, 4, progress).isEmpty(), "An open conversation owns play");
        assertTrue(router.exit(speech, Exit.COMPLETE, progress, () -> released.add("dialogue")));
        var movie = router.poll(40, 4, progress).orElseThrow();
        assertTrue(router.exit(movie, Exit.SKIP, progress, () -> released.add("cinematic")));
        assertFalse(router.exit(movie, Exit.COMPLETE, progress, () -> fail("Release must not run twice")));
        assertEquals(List.of("dialogue", "cinematic"), released);
        assertTrue(progress.autosave().pending());
        var reloaded = new RunProgress(SaveCodec.decode(SaveCodec.encode(progress.snapshot(start.player(), 25))));
        router.enterRoom(triggers);
        assertTrue(router.poll(10, 4, reloaded).isEmpty());
        assertTrue(router.poll(40, 4, reloaded).isEmpty());
        assertFalse(reloaded.autosave().pending());
    }

    @Test void cancelAndErrorHandBackInputWithoutImmediateReentryOrAStaleReceipt() {
        var progress = new RunProgress(SaveSlots.newRun(92L, ROOM, 100, 50));
        var input = new ActionInput();
        var router = new SceneTriggerController();
        var triggers = pair();
        router.enterRoom(triggers);
        var speech = router.poll(10, 4, progress).orElseThrow();
        input.focus(Focus.DIALOGUE);
        input.keyDown(Keys.ESCAPE);
        assertTrue(input.takeMenuBack());
        assertTrue(router.exit(speech, Exit.CANCEL, progress, () -> input.focus(Focus.GAMEPLAY)));
        input.keyDown(Keys.ESCAPE); // Key repeat from the dialogue close
        assertFalse(input.takePress(Action.PAUSE));
        input.keyUp(Keys.ESCAPE);
        assertTrue(router.poll(10, 4, progress).isEmpty());
        var movie = router.poll(40, 4, progress).orElseThrow();
        input.focus(Focus.CINEMATIC);
        input.keyDown(Keys.SPACE);
        input.keyDown(Keys.ESCAPE);
        assertFalse(input.takeMenuBack());
        assertFalse(input.takePress(Action.DODGE));
        assertTrue(router.exit(movie, Exit.ERROR, progress, () -> input.focus(Focus.GAMEPLAY)));
        assertEquals(Focus.GAMEPLAY, input.focus());
        assertFalse(progress.autosave().pending());
        assertTrue(router.poll(40, 4, progress).isEmpty());
        var retrySpeech = router.poll(10, 4, progress).orElseThrow();
        assertFalse(router.exit(speech, Exit.COMPLETE, progress, () -> fail("Old lease completed a retry")));
        assertTrue(router.exit(retrySpeech, Exit.COMPLETE, progress, () -> {}));
        assertNotNull(router.poll(40, 4, progress).orElseThrow());
    }

    private static List<MapSceneTriggers.Trigger> pair() {
        var map = new TiledMap();
        var layer = layer(map);
        add(layer, "speech", 10, "dialogueNode", "rogueknight:dialogue/hearth/ask");
        add(layer, "movie", 40, "cutscene", "hearth");
        return MapSceneTriggers.read("fixture.tmx", ROOM, map);
    }

    private static MapLayer layer(TiledMap map) {
        var layer = new MapLayer();
        layer.setName(MapSceneTriggers.LAYER);
        map.getLayers().add(layer);
        return layer;
    }

    private static RectangleMapObject add(MapLayer layer, String name, int x, String key, String value) {
        var object = new RectangleMapObject(x, 4, 10, 10);
        object.setName(name);
        object.getProperties().put(key, value);
        layer.getObjects().add(object);
        return object;
    }
}

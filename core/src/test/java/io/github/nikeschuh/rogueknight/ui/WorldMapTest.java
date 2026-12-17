package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.Input;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.ActionInput.Focus;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class WorldMapTest {
    @Test void playerProjectionStaysExactThroughPanZoomRecenterAndResize() {
        var camera = new WorldMapCamera(640, 360, 284.5f, 151.25f);
        var original = new WorldMapCamera.Bounds(20, 57, 940, 570);
        var resized = new WorldMapCamera.Bounds(20, 57, 600, 289);
        assertEquals(490f, camera.project(original).screenX(284.5f), .001f);
        camera.pan(original, -62, 25);
        var panned = camera.project(original);
        assertEquals(552f, panned.screenX(284.5f), .001f);
        assertEquals(317f, panned.screenY(151.25f), .001f);
        float anchorX = 390, anchorY = 250;
        float mapX = panned.mapX(anchorX), mapY = panned.mapY(anchorY);
        camera.zoom(original, 3, anchorX, anchorY);
        var zoomed = camera.project(original);
        assertEquals(anchorX, zoomed.screenX(mapX), .001f);
        assertEquals(anchorY, zoomed.screenY(mapY), .001f);
        var small = camera.project(resized);
        assertEquals(284.5f, small.mapX(small.screenX(284.5f)), .001f);
        assertEquals(151.25f, small.mapY(small.screenY(151.25f)), .001f);
        camera.recenter(284.5f, 151.25f);
        assertEquals(320f, camera.project(resized).screenX(284.5f), .001f);
        assertEquals(201.5f, camera.project(resized).screenY(151.25f), .001f);
        assertEquals(small.scale(), camera.project(resized).scale());
    }

    @Test void reboundToggleAndCloseNeverLeakMenuClickOrAttacks() {
        var input = new ActionInput();
        assertEquals("", input.bindings().bind(Control.WORLD_MAP, Input.Keys.B));
        input.keyDown(Input.Keys.B);
        assertTrue(input.takePress(Action.WORLD_MAP));
        input.focus(Focus.WORLD_MAP);
        var map = new WorldMapView(640, 360, 320, 180);
        input.keyDown(Input.Keys.B); // still held from opening frame
        input.keyDown(Input.Keys.J);
        input.scrolled(0, -1);
        assertFalse(map.update(input, 980, 600, .016f, 320, 180));
        assertFalse(input.takePress(Action.ATTACK));
        assertEquals(0, input.takeDialogueScroll());
        input.keyUp(Input.Keys.B);
        input.keyDown(Input.Keys.B);
        assertTrue(map.update(input, 980, 600, .016f, 320, 180));
        input.focus(Focus.MENU);
        input.keyDown(Input.Keys.B);
        assertFalse(input.takePress(Action.WORLD_MAP));
        input.keyUp(Input.Keys.B);
        input.keyDown(Input.Keys.B);
        assertTrue(input.takePress(Action.WORLD_MAP));
        input.focus(Focus.WORLD_MAP);
        input.touchDown(950, 30, 0, Input.Buttons.LEFT);
        assertTrue(map.update(input, 980, 600, .016f, 320, 180));
        input.focus(Focus.GAMEPLAY);
        input.touchDown(950, 30, 0, Input.Buttons.LEFT);
        assertFalse(input.takePress(Action.ATTACK));
        input.touchUp(950, 30, 0, Input.Buttons.LEFT);
        input.touchDown(950, 30, 0, Input.Buttons.LEFT);
        assertTrue(input.takePress(Action.ATTACK));
    }
}

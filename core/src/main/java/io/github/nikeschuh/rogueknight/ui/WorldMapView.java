package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;
import io.github.nikeschuh.rogueknight.world.MinimapModel;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.function.Predicate;

/** Full-window cartography layer. It reads the same explored terrain as the corner map. */
public final class WorldMapView {
    private static final int MARGIN = 20;
    private static final int HEADER = 74;
    private static final int FOOTER = 57;
    private static final float PAN_SPEED = 360f;
    private final WorldMapCamera camera;
    private ActionInput.Aim drag;

    public WorldMapView(float width, float height, float playerX, float playerY) {
        camera = new WorldMapCamera(width, height, playerX, playerY);
    }

    /** True means the player requested close. The caller owns focus and simulation. */
    public boolean update(ActionInput input, int width, int height, float delta, float px, float py) {
        if (!input.active()) { drag = null; return false; }
        if (input.takeMenuBack() || input.takePress(Action.WORLD_MAP)) return true;
        var viewport = mapBounds(width, height);
        if (viewport.width() <= 0 || viewport.height() <= 0) return false;
        int zoom = (input.takePress(Action.MAP_ZOOM_IN) ? 1 : 0) - (input.takePress(Action.MAP_ZOOM_OUT) ? 1 : 0);
        boolean recenter = input.takePress(Action.CONFIRM);
        var click = input.takeMenuClick().orElse(null);
        if (click != null) {
            float y = height - 1 - click.screenY();
            if (button(width, height, 0).contains(click.screenX(), y)) return true;
            if (button(width, height, 1).contains(click.screenX(), y)) recenter = true;
            if (button(width, height, 2).contains(click.screenX(), y)) zoom++;
            if (button(width, height, 3).contains(click.screenX(), y)) zoom--;
            drag = viewport.contains(click.screenX(), y) ? click : null;
        }
        if (zoom != 0) camera.zoom(viewport, zoom, viewport.x() + viewport.width() * .5f,
            viewport.y() + viewport.height() * .5f);
        var aim = input.aim().orElse(null);
        int wheel = input.takeMapScroll();
        if (aim != null && viewport.contains(aim.screenX(), height - 1 - aim.screenY())) {
            camera.zoom(viewport, -wheel, aim.screenX(), height - 1 - aim.screenY());
        }
        if (!input.menuPointerDown() || aim == null) drag = null;
        else if (drag != null) {
            camera.pan(viewport, drag.screenX() - aim.screenX(), aim.screenY() - drag.screenY());
            drag = aim;
        }
        float distance = Math.min(.05f, Math.max(0, delta)) * PAN_SPEED;
        camera.pan(viewport, distance * axis(input, Action.WALK_LEFT, Action.WALK_RIGHT),
            distance * axis(input, Action.WALK_DOWN, Action.WALK_UP));
        if (recenter) camera.recenter(px, py);
        return false;
    }

    private static int axis(ActionInput input, Action negative, Action positive) {
        return (input.held(positive) ? 1 : 0) - (input.held(negative) ? 1 : 0);
    }

    private static WorldMapCamera.Bounds mapBounds(int width, int height) {
        return new WorldMapCamera.Bounds(MARGIN, FOOTER, width - MARGIN * 2, height - HEADER - FOOTER);
    }

    private static WorldMapCamera.Bounds button(int width, int height, int n) {
        int size = switch (n) { case 0 -> 84; case 1 -> 112; default -> 36; };
        int offset = switch (n) { case 0 -> 84; case 1 -> 204; case 2 -> 248; default -> 292; };
        return new WorldMapCamera.Bounds(width - MARGIN - offset, height - 49, size, 33);
    }

    public void draw(SpriteBatch batch, Skin skin, Texture pixel, MinimapModel model, Predicate<String> exits,
                     int width, int height, String roomName, float px, float py, ActorFacing facing, ActionInput input) {
        var viewport = mapBounds(width, height);
        if (viewport.width() <= 0 || viewport.height() <= 0) return;
        float oldColor = batch.getPackedColor();
        batch.setColor(.08f, .07f, .092f, 1);
        batch.draw(pixel, 0, 0, width, height);
        batch.setColor(.32f, .27f, .22f, 1);
        batch.draw(pixel, viewport.x() - 1, viewport.y() - 1, viewport.width() + 2, viewport.height() + 2);
        batch.setColor(.038f, .033f, .054f, 1);
        batch.draw(pixel, viewport.x(), viewport.y(), viewport.width(), viewport.height());
        batch.flush();
        if (ScissorStack.pushScissors(new Rectangle(viewport.x(), viewport.y(), viewport.width(), viewport.height()))) {
            try {
                var p = camera.project(viewport);
                var terrain = model.terrain(p.mapX(viewport.x()), p.mapY(viewport.y()),
                    p.mapX(viewport.x() + viewport.width()), p.mapY(viewport.y() + viewport.height()));
                batch.setColor(.24f, .21f, .32f, 1);
                for (var floor : terrain.floor()) rectangle(batch, pixel, p, floor);
                batch.setColor(.60f, .51f, .54f, 1);
                for (var wall : terrain.walls()) rectangle(batch, pixel, p, wall);
                for (var mark : model.markers(exits)) {
                    symbol(batch, pixel, Math.round(p.screenX(mark.x())), Math.round(p.screenY(mark.y())), mark.kind());
                }
                int x = Math.round(p.screenX(px)), y = Math.round(p.screenY(py));
                batch.setColor(.10f, .07f, .14f, 1);
                batch.draw(pixel, x - 8, y - 8, 17, 17);
                batch.setColor(.99f, .95f, .83f, 1);
                MinimapView.arrow(batch, pixel, x, y, facing, 2);
            } finally {
                batch.flush();
                ScissorStack.popScissors();
            }
        }
        batch.setColor(1, 1, 1, 1);
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        title.draw(batch, "World map", MARGIN, height - 14);
        font.draw(batch, roomName, MARGIN, height - 43, Math.max(1, width - 2 * MARGIN - 303), Align.left, true);
        String[] labels = {"Close", "Recenter", "+", "-"};
        var aim = input.aim().orElse(null);
        for (int i = 0; i < labels.length; i++) {
            var b = button(width, height, i);
            boolean hovered = aim != null && b.contains(aim.screenX(), height - 1 - aim.screenY());
            skin.getDrawable(hovered ? "hover" : "panel").draw(batch, b.x(), b.y(), b.width(), b.height());
            font.draw(batch, labels[i], b.x(), b.y() + b.height() - 8, b.width(), Align.center, false);
        }
        symbol(batch, pixel, MARGIN + 5, 39, MinimapModel.Kind.SHRINE);
        symbol(batch, pixel, MARGIN + 98, 39, MinimapModel.Kind.EXIT);
        font.draw(batch, "Shrine", MARGIN + 15, 47);
        font.draw(batch, "Exit", MARGIN + 108, 47);
        font.draw(batch, "Enter: recenter   |   " + input.bindings().label(Control.WORLD_MAP) + " / Esc: close",
            MARGIN + 173, 47);
        font.draw(batch, "Arrows / drag: pan   |   Wheel / +/-: zoom", MARGIN, 22);
        font.setColor(1, 1, 1, 1);
        title.setColor(1, 1, 1, 1);
        batch.setPackedColor(oldColor);
    }

    private static void symbol(SpriteBatch batch, Texture pixel, int x, int y, MinimapModel.Kind kind) {
        if (kind == MinimapModel.Kind.SHRINE) {
            batch.setColor(.98f, .65f, .27f, 1);
            batch.draw(pixel, x - 1, y - 5, 3, 11);
            batch.draw(pixel, x - 5, y - 1, 11, 3);
        } else {
            batch.setColor(.43f, .83f, .79f, 1);
            batch.draw(pixel, x - 4, y - 4, 9, 9);
            batch.setColor(.05f, .12f, .16f, 1);
            batch.draw(pixel, x - 2, y - 2, 5, 5);
        }
        batch.setColor(1, 1, 1, 1);
    }

    private static void rectangle(SpriteBatch batch, Texture pixel, WorldMapCamera.Projection p, RoomMap.Box box) {
        int x = Math.round(p.screenX(box.x())), y = Math.round(p.screenY(box.y()));
        batch.draw(pixel, x, y, Math.max(1, Math.round(p.screenX(box.x() + box.width())) - x),
            Math.max(1, Math.round(p.screenY(box.y() + box.height())) - y));
    }
}

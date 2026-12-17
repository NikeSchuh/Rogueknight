package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import io.github.nikeschuh.rogueknight.assets.ActorSpriteSet.Sprite;
import io.github.nikeschuh.rogueknight.world.SceneDepth;
import io.github.nikeschuh.rogueknight.world.SceneDepth.Anchor;
import io.github.nikeschuh.rogueknight.world.SceneDepth.Bounds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class RoomDepthRenderer {
    private record Piece(TextureRegion region, float x, float y) {}

    private static final class Prop {
        final Anchor anchor;
        final Bounds bounds;
        final boolean fades;
        final List<Piece> tiles;
        float alpha = 1f;

        Prop(String name, Bounds bounds, boolean fades, List<Piece> tiles) {
            this.anchor = new Anchor(name, bounds.y(), false);
            this.bounds = bounds;
            this.fades = fades;
            this.tiles = List.copyOf(tiles);
        }
    }

    record Companion(String id, Sprite sprite, double x, double y) {}
    private record Actor(Sprite sprite, Bounds pixels, boolean flash) {}
    private record Draw(Anchor anchor, Prop prop, Actor actor) {}
    private final List<Prop> props = new ArrayList<>();
    private final List<Draw> order = new ArrayList<>();

    RoomDepthRenderer(TiledMap map) {
        var depth = map.getLayers().get("depth");
        if (depth == null) return;
        for (var object : depth.getObjects()) {
            if (!(object instanceof RectangleMapObject rectangle) || object.getName() == null) {
                throw new IllegalArgumentException("Depth objects must be named rectangles");
            }
            var b = rectangle.getRectangle();
            var tiles = new ArrayList<Piece>();
            collect(map, "uprights", b.x, b.y, b.width, b.height, tiles);
            collect(map, "overheads", b.x, b.y, b.width, b.height, tiles);
            if (tiles.isEmpty()) throw new IllegalArgumentException("Depth object has no tiles: " + object.getName());
            boolean fades = object.getProperties().get("fade", false, Boolean.class);
            props.add(new Prop(object.getName(), new Bounds(b.x, b.y, b.width, b.height), fades, tiles));
        }
    }

    private static void collect(TiledMap map, String layerName, float x, float y, float width, float height,
                                List<Piece> out) {
        var source = map.getLayers().get(layerName);
        if (!(source instanceof TiledMapTileLayer layer)) return;
        float tileWidth = layer.getTileWidth();
        float tileHeight = layer.getTileHeight();
        for (int row = Math.round(y / tileHeight); row < Math.round((y + height) / tileHeight); row++) {
            for (int column = Math.round(x / tileWidth); column < Math.round((x + width) / tileWidth); column++) {
                var cell = layer.getCell(column, row);
                if (cell == null || cell.getTile() == null) continue;
                if (cell.getRotation() != 0) throw new IllegalArgumentException("Rotated depth tiles are not supported");
                var tile = cell.getTile();
                var region = new TextureRegion(tile.getTextureRegion());
                region.flip(cell.getFlipHorizontally(), cell.getFlipVertically());
                out.add(new Piece(region, column * tileWidth + tile.getOffsetX(), row * tileHeight + tile.getOffsetY()));
            }
        }
    }

    void draw(SpriteBatch batch, Sprite actorSprite, double actorX, double actorY, float delta, boolean flash,
              Companion companion) {
        var actor = actorAnchor(actorY);
        var pixels = actorPixels(actorSprite, actorX, actorY);
        order.clear();
        for (var prop : props) {
            prop.alpha = SceneDepth.fade(prop.alpha, SceneDepth.targetAlpha(prop.anchor, prop.bounds, prop.fades, actor, pixels), delta);
            order.add(new Draw(prop.anchor, prop, null));
        }
        order.add(new Draw(actor, null, new Actor(actorSprite, pixels, flash)));
        if (companion != null) {
            var bounds = actorPixels(companion.sprite(), companion.x(), companion.y());
            order.add(new Draw(new Anchor(companion.id(), (float) companion.y(), true), null,
                new Actor(companion.sprite(), bounds, false)));
        }
        order.sort(Comparator.comparing(Draw::anchor, SceneDepth.BACK_TO_FRONT));
        batch.begin();
        for (var draw : order) {
            var prop = draw.prop();
            if (prop == null) {
                var pose = draw.actor();
                var bounds = pose.pixels();
                batch.setColor(1f, pose.flash() ? .56f : 1f, pose.flash() ? .38f : 1f, 1f);
                batch.draw(pose.sprite().region(), bounds.x(), bounds.y(), bounds.width(), bounds.height());
            } else {
                batch.setColor(1f, 1f, 1f, prop.alpha);
                for (var tile : prop.tiles) batch.draw(tile.region(), tile.x(), tile.y());
            }
        }
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    static void protectActor(SpriteBatch batch, Sprite sprite, double x, double y) {
        var pixels = actorPixels(sprite, x, y);
        batch.begin();
        batch.setColor(1, 1, 1, 1);
        batch.draw(sprite.region(), pixels.x(), pixels.y(), pixels.width(), pixels.height());
        batch.end();
    }

    List<PlayDebugView.Pivot> pivots() {
        return props.stream()
            .map(prop -> new PlayDebugView.Pivot(prop.bounds.x() + prop.bounds.width() / 2, prop.anchor.footY()))
            .toList();
    }

    void verifyArch(Sprite sprite) {
        var arch = props.stream().filter(p -> p.anchor.id().equals("south-arch")).findFirst().orElseThrow();
        float center = arch.bounds.x() + arch.bounds.width() / 2;
        float behind = arch.anchor.footY() + 8;
        float inFront = arch.anchor.footY() - 5;
        if (SceneDepth.targetAlpha(arch.anchor, arch.bounds, arch.fades, actorAnchor(behind), actorPixels(sprite, center, behind))
                != SceneDepth.FADED_ALPHA
            || SceneDepth.targetAlpha(arch.anchor, arch.bounds, arch.fades, actorAnchor(inFront), actorPixels(sprite, center, inFront)) != 1f
            || SceneDepth.BACK_TO_FRONT.compare(actorAnchor(behind), arch.anchor) >= 0
            || SceneDepth.BACK_TO_FRONT.compare(actorAnchor(inFront), arch.anchor) <= 0) {
            throw new IllegalStateException("Ashwick arch depth or fade is wrong");
        }
    }

    private static Anchor actorAnchor(double y) {
        return new Anchor("rowan", (float) y, true);
    }

    private static Bounds actorPixels(Sprite sprite, double x, double y) {
        return new Bounds(Math.round(x) - sprite.pivotX(), Math.round(y) - sprite.pivotY(),
            sprite.region().getRegionWidth(), sprite.region().getRegionHeight());
    }
}

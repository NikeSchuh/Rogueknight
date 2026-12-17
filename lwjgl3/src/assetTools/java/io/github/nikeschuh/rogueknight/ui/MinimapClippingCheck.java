package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.MinimapModel;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.lwjgl.opengl.GL11;

/** Real OpenGL assertions for a player arrow pointing out of the minimap clip on its left edge. */
public final class MinimapClippingCheck extends ApplicationAdapter {
    private static final int[][] SIZES = {{1280, 720}, {640, 420}};
    private SpriteBatch batch;
    private Texture pixel;
    private MinimapModel model;
    private int step;

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Minimap Clipping Check");
        config.setWindowedMode(1280, 720);
        config.disableAudio(true);
        new Lwjgl3Application(new MinimapClippingCheck(), config);
    }

    @Override public void create() {
        batch = new SpriteBatch();
        var white = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        white.drawPixel(0, 0, 0xffffffff);
        pixel = new Texture(white);
        white.dispose();
        var run = new RunProgress(SaveSlots.newRun(149, RoomTravel.ENTRY, 0, 48));
        model = new MinimapModel(RoomTravel.ENTRY, room(), run);
    }

    @Override public void render() {
        int width = Gdx.graphics.getWidth(), height = Gdx.graphics.getHeight();
        if (width != SIZES[step][0] || height != SIZES[step][1]) return;
        var frame = MinimapView.layout(width, height);
        var p = MinimapView.project(frame, model.width(), model.height(), 0, 48);
        int x = p.x(0), y = p.y(48);
        var backdropSample = render(width, height, 60, x - 1, y); // arrow away from the border
        var probe = render(width, height, 0, x - 1, y); // arrow straddles the inner edge
        require(probe == backdropSample, "Clipping allowed the player arrow onto outer panel chrome");
        require((pixel(x, y) >>> 24) > 225, "Clipping removed visible half of player arrow");
        require(pixel(2, 2) == 0xffffffff, "Scissor was not released for the next HUD draw");
        require(ScissorStack.peekScissors() == null && !GL11.glIsEnabled(GL20.GL_SCISSOR_TEST), "Leaked GL scissor");
        if (++step < SIZES.length) {
            require(Gdx.graphics.setWindowedMode(SIZES[step][0], SIZES[step][1]), "Window resize failed");
        } else {
            Gdx.app.log("T149", "Minimap frame and visible arrow pixels verified at 1280x720 and 640x420");
            Gdx.app.exit();
        }
    }

    private int render(int width, int height, float playerX, int readX, int readY) {
        ScreenUtils.clear(0, 0, 0, 1);
        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, width, height));
        batch.begin();
        MinimapView.draw(batch, pixel, model, ignored -> true, width, height, playerX, 48, ActorFacing.WEST);
        batch.draw(pixel, 2, 2, 1, 1);
        batch.end();
        return pixel(readX, readY);
    }

    private static int pixel(int x, int y) {
        var pixmap = Pixmap.createFromFrameBuffer(x, y, 1, 1);
        try { return pixmap.getPixel(0, 0); }
        finally { pixmap.dispose(); }
    }

    private static RoomMap room() {
        var map = new TiledMap();
        for (String name : new String[] { "ground", "walls", "overheads" }) {
            var layer = new TiledMapTileLayer(200, 8, 16, 16);
            layer.setName(name);
            map.getLayers().add(layer);
        }
        var collision = new MapLayer();
        collision.setName("collision");
        map.getLayers().add(collision);
        var spawns = new MapLayer();
        spawns.setName("spawns");
        var spawn = new RectangleMapObject(40, 40, 4, 4);
        spawn.setName("player");
        spawns.getObjects().add(spawn);
        map.getLayers().add(spawns);
        return new RoomMap("minimap-clipping-fixture", map);
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new IllegalStateException(message);
    }

    @Override public void dispose() {
        if (batch != null) batch.dispose();
        if (pixel != null) pixel.dispose();
    }
}

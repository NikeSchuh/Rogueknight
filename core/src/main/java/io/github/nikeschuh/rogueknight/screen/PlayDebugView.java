package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.List;

/** Optional development hook. The normal launcher supplies no implementation. */
public interface PlayDebugView {
    record Pivot(float x, float y) {}

    /** Process the toggle and return whether this frame should collect timings and draw. */
    boolean frame(boolean allowToggle);
    void world(Matrix4 projection, RoomMap room, List<Pivot> propPivots, double playerX, double playerY);
    void hud(SpriteBatch batch, BitmapFont font, int height, String mapId, long seed, long tick, long elapsedNanos);
    void dispose();
}

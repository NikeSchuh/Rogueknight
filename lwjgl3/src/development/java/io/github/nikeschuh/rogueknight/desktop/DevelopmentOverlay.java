package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import io.github.nikeschuh.rogueknight.screen.PlayDebugView;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.List;
import java.util.Locale;

final class DevelopmentOverlay implements PlayDebugView {
    private final ShapeRenderer lines = new ShapeRenderer();
    private boolean visible;

    DevelopmentOverlay(boolean visible) {
        this.visible = visible;
    }

    @Override public boolean frame(boolean allowToggle) {
        if (allowToggle && Gdx.input.isKeyJustPressed(Input.Keys.F3)) visible = !visible;
        return visible;
    }

    @Override public void world(Matrix4 projection, RoomMap room, List<Pivot> propPivots, double playerX, double playerY) {
        lines.setProjectionMatrix(projection);
        lines.begin(ShapeRenderer.ShapeType.Line);
        lines.setColor(Color.SALMON);
        for (var solid : room.collision()) lines.rect(solid.x(), solid.y(), solid.width(), solid.height());

        float x = Math.round(playerX);
        float y = Math.round(playerY);
        lines.setColor(Color.CYAN);
        lines.rect(x - FootCollision.WIDTH / 2f, y - FootCollision.HEIGHT / 2f, FootCollision.WIDTH, FootCollision.HEIGHT);

        lines.setColor(Color.GOLD);
        for (var pivot : propPivots) cross(pivot.x(), pivot.y());
        lines.setColor(Color.MAGENTA);
        cross(x, y);
        lines.end();
    }

    private void cross(float x, float y) {
        lines.line(x - 3, y, x + 3, y);
        lines.line(x, y - 3, x, y + 3);
    }

    @Override public void hud(SpriteBatch batch, BitmapFont font, int height, String mapId, long seed, long tick,
                              long elapsedNanos) {
        float x = 28;
        font.setColor(Color.CYAN);
        font.draw(batch, "DEV (F3) | Map: " + mapId, x, height - 220);
        font.draw(batch, "Seed: " + seed + "   Tick: " + tick, x, height - 239);
        font.draw(batch, String.format(Locale.ROOT, "Tick step: %.3f ms   Last update: %.3f ms",
            1000.0 / FixedStepClock.TICKS_PER_SECOND, elapsedNanos / 1_000_000.0), x, height - 258);
        font.setColor(Color.WHITE);
    }

    @Override public void dispose() {
        lines.dispose();
    }
}

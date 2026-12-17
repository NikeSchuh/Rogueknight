package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import io.github.nikeschuh.rogueknight.screen.PlayDebugView;
import io.github.nikeschuh.rogueknight.screen.CombatArtPreview.Request;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Ranges;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.List;
import java.util.Locale;
import java.util.Map;

final class DevelopmentOverlay implements PlayDebugView {
    private final ShapeRenderer lines = new ShapeRenderer();
    private boolean visible;
    private final boolean failWorldShader;

    DevelopmentOverlay(boolean visible, boolean failWorldShader) {
        this.visible = visible;
        this.failWorldShader = failWorldShader;
    }

    @Override public boolean frame(boolean allowToggle) {
        if (allowToggle && Gdx.input.isKeyJustPressed(Input.Keys.F3)) visible = !visible;
        return visible;
    }

    @Override public boolean failWorldShaderCompilation() { return failWorldShader; }

    @Override public boolean enemyCombatPreview() { return Gdx.input.isKeyJustPressed(Input.Keys.F11); }

    @Override public boolean navigationPreview() { return Gdx.input.isKeyJustPressed(Input.Keys.F10); }

    @Override public boolean audioProbe() { return Gdx.input.isKeyJustPressed(Input.Keys.F1); }

    @Override public boolean hudStatsPreview() { return Gdx.input.isKeyJustPressed(Input.Keys.F2); }

    @Override public boolean bossStrike() { return Gdx.input.isKeyJustPressed(Input.Keys.F4); }

    @Override public boolean floorZonePreview() { return Gdx.input.isKeyJustPressed(Input.Keys.F5); }

    @Override public boolean projectilePreview() { return Gdx.input.isKeyJustPressed(Input.Keys.F12); }

    @Override public Request combatArtPreview() {
        if (!visible) return Request.NONE;
        if (Gdx.input.isKeyJustPressed(Input.Keys.B)) return Request.BOW;
        if (Gdx.input.isKeyJustPressed(Input.Keys.C)) return Request.CAST;
        if (Gdx.input.isKeyJustPressed(Input.Keys.V)) return Request.DEVICE;
        return Request.NONE;
    }

    @Override public boolean testStrike() { return Gdx.input.isKeyJustPressed(Input.Keys.F6); }

    @Override public ActorPreview actorPreview() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.F7)) return ActorPreview.STAGGER;
        if (Gdx.input.isKeyJustPressed(Input.Keys.F8)) return ActorPreview.FALL;
        if (Gdx.input.isKeyJustPressed(Input.Keys.F9)) return ActorPreview.RESET;
        return ActorPreview.NONE;
    }

    @Override public EnemyPerception perceptionScout(RoomMap room) {
        return "Ashwick Entry".equals(room.title())
            ? new EnemyPerception(new Point(96, 104), new Ranges(112, 68, 128)) : null;
    }

    @Override public List<Target> sparringTargets(RoomMap room) {
        if (!"Ashwick Entry".equals(room.title())) return List.of();
        return List.of(dummy(2, 224, 43), dummy(3, 264, 36));
    }

    private static Target dummy(long id, double x, double y) {
        return new Target(id, Faction.ENEMY, new Bounds(x - 5, y - 5, 10, 10),
            new ResourcePool(100), new Defense(0, Map.of()));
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

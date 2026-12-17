package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception;

import java.util.List;

/** Optional development hook. The normal launcher supplies no implementation. */
public interface PlayDebugView {
    record Pivot(float x, float y) {}
    enum ActorPreview { NONE, STAGGER, FALL, RESET }
    default ActorPreview actorPreview() { return ActorPreview.NONE; }
    default CombatArtPreview.Request combatArtPreview() { return CombatArtPreview.Request.NONE; }
    default boolean testStrike() { return false; }
    default boolean audioProbe() { return false; }
    default boolean hudStatsPreview() { return false; }
    default boolean bossStrike() { return false; }
    default boolean floorZonePreview() { return false; }
    default boolean projectilePreview() { return false; }
    default boolean navigationPreview() { return false; }
    default boolean enemyCombatPreview() { return false; }
    default boolean failWorldShaderCompilation() { return false; }
    default List<Target> sparringTargets(RoomMap room) { return List.of(); }
    default EnemyPerception perceptionScout(RoomMap room) { return null; }

    /** Process the toggle and return whether this frame should collect timings and draw. */
    boolean frame(boolean allowToggle);
    void world(Matrix4 projection, RoomMap room, List<Pivot> propPivots, double playerX, double playerY);
    void hud(SpriteBatch batch, BitmapFont font, int height, String mapId, long seed, long tick, long elapsedNanos);
    void dispose();
}

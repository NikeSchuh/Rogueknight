package io.github.nikeschuh.rogueknight.ui;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.screen.WorldViewport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BossHudModelTest {
    private static final Bounds BOSS = new Bounds(93, 94, 14, 12);
    private static final WorldViewport.Point AIM = new WorldViewport.Point(100, 100);

    @Test
    void barAndLabelAreBothAbsentOnDeathOrEncounterExit() {
        var world = new WorldViewport();
        world.resize(1280, 720);
        world.follow(100, 100);
        assertNotNull(BossHudModel.visible("Boss", 72, 72, true, BOSS, world, AIM).targetLabel());
        assertNull(BossHudModel.visible("Boss", 0, 72, true, BOSS, world, AIM));
        assertNull(BossHudModel.visible("Boss", 72, 72, false, BOSS, world, AIM));
    }

    @Test
    void hoverBadgeUsesResizedWorldCoordinatesAndOnlyAppearsOnTarget() {
        var world = new WorldViewport();
        world.resize(1000, 700);
        world.follow(100, 100);
        var visible = BossHudModel.visible("Ashwick Bellguard", 27, 72, true, BOSS, world, AIM);
        assertEquals(27, visible.health());
        assertEquals(72, visible.maximum());
        assertEquals(new WorldViewport.Point(500, 356), visible.targetLabel());
        assertEquals(AIM, world.unproject(500, 350).orElseThrow());
        var notHovering = BossHudModel.visible("Boss", 27, 72, true, BOSS, world, new WorldViewport.Point(20, 20));
        assertNull(notHovering.targetLabel());
        world.follow(900, 900);
        assertNull(BossHudModel.visible("Boss", 27, 72, true, BOSS, world, AIM).targetLabel());
    }
}

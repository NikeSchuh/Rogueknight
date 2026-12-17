package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class FootCollisionTest {
    private final FootCollision pillar = new FootCollision(96, 96, List.of(new RoomMap.Box(32, 32, 16, 16)));

    @Test
    void blockedHorizontalAxisStillSlidesUpAndClearsPillar() {
        var play = new PlaySimulation(pillar, 24, 40);
        play.step(1, 1);
        assertEquals(24.0, play.x());
        assertTrue(play.y() > 40.0);
        for (int i = 0; i < 24; i++) {
            play.step(1, 1);
            assertTrue(pillar.canStand(play.x(), play.y()));
        }
        assertTrue(play.x() > 24.0, "X movement should resume after the pillar");
        assertTrue(play.y() > 53.0);
    }

    @Test
    void blockedVerticalAxisStillSlidesSideways() {
        var play = new PlaySimulation(pillar, 40, 27);
        play.step(-1, 1);
        assertTrue(play.x() < 40.0);
        assertEquals(27.0, play.y());
        assertTrue(pillar.canStand(play.x(), play.y()));
    }

    @Test
    void bothMapEdgesStopTheFullFootprintWithoutBorderWallObjects() {
        var empty = new FootCollision(96, 64, List.of());
        var play = new PlaySimulation(empty, 48, 32);
        for (int i = 0; i < 120; i++) play.step(1, 1);
        assertEquals(88.0, play.x());
        assertEquals(59.0, play.y());
        for (int i = 0; i < 120; i++) play.step(-1, -1);
        assertEquals(8.0, play.x());
        assertEquals(5.0, play.y());
    }

    @Test
    void largeStepsCannotTunnelThroughAPillar() {
        assertEquals(new FootCollision.Position(24, 40), pillar.move(16, 40, 100, 0));
        assertEquals(new FootCollision.Position(56, 40), pillar.move(64, 40, -100, 0));
    }
}

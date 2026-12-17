package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ImpactPushTest {
    @Test
    void pushIsDirectionalAndCannotGoThroughThinWall() {
        var push = new ImpactPush();
        var collision = new FootCollision(120, 120, List.of(new RoomMap.Box(30, 0, 1, 120)));
        var motion = new PlaySimulation(collision, 20, 50, (heading, moved) -> {},
            CombatAttributes.forRowan(), push::step);
        push.start(new Point(14, 50), new Point(20, 50));
        for (int tick = 0; tick < 4; tick++) motion.step(0, 0);
        assertEquals(22, motion.x(), .001);
        assertEquals(50, motion.y(), .001);
        assertNull(push.step());
    }

    @Test
    void newImpulseReplacesTheOldOneAndEndsAfterFourTicks() {
        var push = new ImpactPush();
        push.start(new Point(14, 50), new Point(20, 50));
        assertTrue(push.step().dx() > 0);
        push.start(new Point(20, 40), new Point(20, 50));
        double distance = 0;
        for (int tick = 0; tick < 4; tick++) {
            var next = push.step();
            assertEquals(0, next.dx());
            distance += next.dy();
        }
        assertEquals(6, distance, .001);
        assertNull(push.step());
    }
}

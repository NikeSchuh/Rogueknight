package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.world.EnemyNavigation.Walker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class EnemyNavigationTest {
    @Test
    void twoEnemiesQueueAndPassThroughTheSameOneCellDoorway() {
        var collision = new FootCollision(160, 112, List.of(
            new RoomMap.Box(80, 0, 16, 64), new RoomMap.Box(80, 80, 16, 32)));
        var team = new EnemyNavigation(collision, 1);
        var first = new Walker(1, new Point(40, 72), new Point(120, 56));
        var second = new Walker(2, new Point(24, 72), new Point(120, 88));
        var walkers = List.of(second, first); // Caller order cannot monopolize planning.
        team.step(walkers);
        assertEquals(1, team.repathsUsed());
        assertFalse(first.waypoints().isEmpty());
        assertTrue(second.waypoints().isEmpty());
        team.step(walkers);
        assertEquals(1, team.repathsUsed());
        assertFalse(second.waypoints().isEmpty());
        for (int tick = 0; tick < 360; tick++) {
            team.step(walkers);
            assertTrue(team.repathsUsed() <= 1);
            for (var walker : walkers) {
                var point = walker.position();
                assertTrue(collision.canStand(point.x(), point.y()));
                if (point.x() > 72 && point.x() < 104) assertTrue(point.y() >= 69 && point.y() <= 75);
            }
            assertTrue(Math.abs(first.position().x() - second.position().x()) >= FootCollision.WIDTH
                || Math.abs(first.position().y() - second.position().y()) >= FootCollision.HEIGHT,
                "enemy footprints must never overlap");
        }
        assertTrue(first.arrived());
        assertTrue(second.arrived());
    }

    @Test
    void capsRouteLengthAndContinuesTowardTheReachableGoal() {
        var collision = new FootCollision(512, 64, List.of());
        var path = new GridPathfinder(collision).find(new Point(24, 24), new Point(488, 24));
        assertEquals(GridPathfinder.Status.PREFIX, path.status());
        assertEquals(GridPathfinder.MAX_WAYPOINTS, path.waypoints().size());
        assertTrue(path.expanded() <= GridPathfinder.MAX_EXPANDED);
        var team = new EnemyNavigation(collision, 1);
        var walker = new Walker(1, new Point(24, 24), new Point(488, 24));
        int searches = 0;
        for (int i = 0; i < 500; i++) {
            team.step(List.of(walker));
            searches += team.repathsUsed();
        }
        assertEquals(4, searches);
        assertTrue(walker.arrived());
    }

    @Test
    void unreachableTargetWaitsForRetryInsteadOfWalkingThroughSolidBarrier() {
        var collision = new FootCollision(160, 64, List.of(new RoomMap.Box(80, 0, 16, 64)));
        var start = new Point(24, 24);
        var goal = new Point(120, 24);
        assertEquals(GridPathfinder.Status.NO_ROUTE, new GridPathfinder(collision).find(start, goal).status());
        var team = new EnemyNavigation(collision, 1);
        var walker = new Walker(1, start, goal);
        int searches = 0;
        for (int i = 0; i < 36; i++) {
            team.step(List.of(walker));
            searches += team.repathsUsed();
        }
        assertEquals(3, searches);
        assertEquals(start, walker.position());
        assertFalse(walker.arrived());
    }
}

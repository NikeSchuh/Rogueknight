package io.github.nikeschuh.rogueknight.simulation;

import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.simulation.WalkDirection.*;
import static org.junit.jupiter.api.Assertions.*;

final class WalkDirectionTest {
    @Test
    void allEightDirectionsCoverTheSameDistanceInTwoSeconds() {
        var east = walk(1, 0);
        var northEast = walk(1, 1);
        assertEquals(192.0, east.x(), 1e-9);
        assertEquals(east.x(), Math.hypot(northEast.x(), northEast.y()), 1e-9);
        assertEquals(192.0 / Math.sqrt(2.0), northEast.x(), 1e-9);
        assertEquals(northEast.x(), northEast.y(), 1e-9);

        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                var sim = walk(dx, dy);
                assertEquals(120, sim.ticks());
                assertEquals(dx == 0 && dy == 0 ? 0.0 : 192.0, Math.hypot(sim.x(), sim.y()), 1e-9);
                assertEquals(dx, Math.signum(sim.x()), 0.0);
                assertEquals(dy, Math.signum(sim.y()), 0.0);
            }
        }
    }

    @Test
    void axesMapToTheNamedDirectionsIncludingIdle() {
        var expected = new WalkDirection[][]{
            {SOUTH_WEST, SOUTH, SOUTH_EAST},
            {WEST, IDLE, EAST},
            {NORTH_WEST, NORTH, NORTH_EAST}
        };
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) assertEquals(expected[y+1][x+1], fromAxes(x, y));
        }
        assertThrows(IllegalArgumentException.class, () -> fromAxes(2, 0));
    }

    private static PlaySimulation walk(int x, int y) {
        var simulation = new PlaySimulation();
        long previous = 0;
        for (int frame = 1; frame <= 60; frame++) {
            long next = frame * 1_000_000_000L / 30;
            simulation.advance(next - previous, x, y);
            previous = next;
        }
        return simulation;
    }
}

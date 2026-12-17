package io.github.nikeschuh.rogueknight.simulation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class FixedStepClockTest {
    @Test
    void tenSecondsOfMovementMatchAtThirtyAndOneHundredFortyFourDrawsPerSecond() {
        var slow = simulate(30);
        var fast = simulate(144);
        assertAll(
            () -> assertEquals(600, slow.ticks()),
            () -> assertEquals(600, fast.ticks()),
            () -> assertEquals(960.0, slow.x(), 0.0000001),
            () -> assertEquals(slow.x(), fast.x(), 0.0),
            () -> assertEquals(slow.y(), fast.y(), 0.0)
        );
    }

    @Test
    void catchUpRunsAtMostFiveTicksAndDropsWholeTickDebt() {
        var clock = new FixedStepClock();
        int[] calls = {0};
        Runnable tick = () -> calls[0]++;
        assertEquals(5, clock.advance(2_008_333_334L, tick));
        assertEquals(0, clock.advance(0, tick));
        assertEquals(5, calls[0]);
        assertEquals(0.5, clock.interpolation(), 0.000001);
        assertEquals(1, clock.advance(8_333_333L, tick));
        assertEquals(6, calls[0]);
    }

    private static PlaySimulation simulate(int drawRate) {
        var world = new PlaySimulation();
        long previous = 0;
        for (int frame = 1; frame <= 10 * drawRate; frame++) {
            long now = (long) frame * 1_000_000_000L / drawRate;
            world.advance(now - previous, 1, 0);
            previous = now;
        }
        return world;
    }
}

package io.github.nikeschuh.rogueknight.simulation.replay;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ReplaySessionTest {
    @Test
    void roundTripMatchesLivePositionsCountsAndOrderedLoot() {
        var live = TestReplayCheck.recordSample(0x524F4755454B4E49L);
        var tape = ReplayTape.fromJson(live.tape().toJson());
        assertEquals(live.tape(), tape);
        var result = ReplaySession.replay(tape);
        assertEquals(live.result(), result);
        assertEquals(60, result.ticks());
        assertEquals(16.0, result.x(), 0.0000001);
        assertEquals(32.0, result.y(), 0.0000001);
        assertEquals(3, result.attackStarts());
        assertEquals(3, result.strikes());
        assertEquals(3, result.lootRolls());
    }

    @Test
    void changedTickInputProducesDifferentPositionAndEventCounts() {
        var live = TestReplayCheck.recordSample(7);
        var modified = new java.util.ArrayList<>(live.tape().inputs());
        modified.set(0, new ReplayTape.Input(0, 0, false));
        var result = ReplaySession.replay(new ReplayTape(live.tape().seed(), modified));
        assertNotEquals(live.result().x(), result.x());
        assertEquals(2, result.attackStarts());
        assertEquals(2, result.strikes());
        assertEquals(2, result.lootRolls());
    }

    @Test
    void preservesFullSignedSeedAndRejectsBadActions() {
        var tape = TestReplayCheck.recordSample(Long.MIN_VALUE).tape();
        assertEquals(Long.MIN_VALUE, ReplayTape.fromJson(tape.toJson()).seed());
        var malformed = tape.toJson().replace("\"x\": 1", "\"x\": 2");
        assertThrows(IllegalArgumentException.class, () -> ReplayTape.fromJson(malformed));
    }
}

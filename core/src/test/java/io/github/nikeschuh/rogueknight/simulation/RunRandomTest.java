package io.github.nikeschuh.rogueknight.simulation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class RunRandomTest {
    private static final long SEED = 0x44291B792FA20A40L;
    private static final LootTable<String> DROPS = new LootTable<>(List.of(
        new LootTable.Entry<>("nothing", 5),
        new LootTable.Entry<>("iron", 3),
        new LootTable.Entry<>("amber", 2)
    ));

    @Test
    void varyingCosmeticsNeverChangesTheSameEncounterOrDropSequence() {
        var noEffects = new RunRandom(SEED);
        var particleEffects = new RunRandom(SEED);
        var observed = new ArrayList<String>();

        for (int attempt = 0; attempt < 160; attempt++) {
            for (int particle = 0; particle < attempt % 19; particle++) {
                particleEffects.nextCosmeticFloat();
                particleEffects.nextCosmeticFloat();
            }
            assertEquals(noEffects.nextEncounterIndex(17), particleEffects.nextEncounterIndex(17));
            var expected = DROPS.roll(noEffects);
            observed.add(expected);
            assertEquals(expected, DROPS.roll(particleEffects), "drop at attempt " + attempt);
        }
        assertEquals(3L, observed.stream().distinct().count(), "test must exercise all outcomes");
    }

    @Test
    void encounterAndLootDrawsDoNotAdvanceEachOthersStreams() {
        var quiet = new RunRandom(SEED);
        var busy = new RunRandom(SEED);
        for (int i = 0; i < 80; i++) {
            busy.nextEncounterIndex(17);
            busy.nextEncounterIndex(17);
            assertEquals(DROPS.roll(quiet), DROPS.roll(busy));
        }

        quiet = new RunRandom(SEED);
        busy = new RunRandom(SEED);
        for (int i = 0; i < 80; i++) {
            DROPS.roll(busy);
            DROPS.roll(busy);
            assertEquals(quiet.nextEncounterIndex(17), busy.nextEncounterIndex(17));
        }
    }

    @Test
    void differentRunSeedsProduceDifferentLootSequences() {
        var first = new RunRandom(SEED);
        var second = new RunRandom(SEED + 1);
        var a = new ArrayList<String>();
        var b = new ArrayList<String>();
        for (int i = 0; i < 32; i++) {
            a.add(DROPS.roll(first));
            b.add(DROPS.roll(second));
        }
        assertNotEquals(a, b);
    }
}

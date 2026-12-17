package io.github.nikeschuh.rogueknight.simulation;

import java.util.Random;

/** Run-owned independent streams. Use on the simulation thread. */
public final class RunRandom {
    // Stable domain salts. Changing a salt changes deterministic results for that stream.
    private static final long ENCOUNTERS = 0x454E434F554E5445L;
    private static final long LOOT = 0x4C4F4F545F524E47L;
    private static final long COSMETICS = 0x434F534D45544943L;

    private final Random encounters;
    private final Random loot;
    private final Random cosmetics;

    public RunRandom(long seed) {
        encounters = new Random(mix(seed ^ ENCOUNTERS));
        loot = new Random(mix(seed ^ LOOT));
        cosmetics = new Random(mix(seed ^ COSMETICS));
    }

    public int nextEncounterIndex(int bound) {
        return encounters.nextInt(bound);
    }

    public int nextLootIndex(int bound) {
        return loot.nextInt(bound);
    }

    /** Cosmetic variates are intentionally not shared with gameplay. */
    public float nextCosmeticFloat() {
        return cosmetics.nextFloat();
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}

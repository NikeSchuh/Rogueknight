package io.github.nikeschuh.rogueknight.ui;

import io.github.nikeschuh.rogueknight.combat.ResourcePool;

/** One snapshot drives both a meter's text and its fill, including the live capacity. */
record ResourceReadout(int current, int maximum) {
    static ResourceReadout from(ResourcePool pool) {
        return new ResourceReadout(pool.current(), pool.capacity());
    }

    String label() { return current + "/" + maximum; }
}

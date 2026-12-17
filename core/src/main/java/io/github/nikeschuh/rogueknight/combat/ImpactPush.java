package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation.Motion;

/** A short, non-stacking push. Feed the displacement through the usual world collision sweep. */
public final class ImpactPush {
    private static final int TICKS = 4;
    private double ux;
    private double uy;
    private int remaining;

    public void start(Point source, Point target) {
        double dx = target.x() - source.x();
        double dy = target.y() - source.y();
        double length = Math.hypot(dx, dy);
        if (length < 0.001) return;
        ux = dx / length;
        uy = dy / length;
        remaining = TICKS;
    }

    /** At most six world pixels total. A new hit replaces rather than adds impulses. */
    public Motion step() {
        if (remaining == 0) return null;
        double distance = .6 * remaining--;
        return new Motion(ux * distance, uy * distance);
    }

    public void clear() { remaining = 0; }
}

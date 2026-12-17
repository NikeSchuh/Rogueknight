package io.github.nikeschuh.rogueknight.world;

import java.util.List;
import java.util.Optional;

/** Chooses the single most forward target within a short interaction radius. */
public final class InteractionTargeting {
    public static final double REACH = 56;
    private static final double MIN_ALIGNMENT = 0.60;

    public record Target(String id, String prompt, RoomMap.Box bounds) {
        public double centerX() { return bounds.x() + bounds.width() * 0.5; }
        public double centerY() { return bounds.y() + bounds.height() * 0.5; }
    }

    private InteractionTargeting() {}

    public static Optional<Target> select(List<Target> targets, double x, double y, double facingX, double facingY) {
        double heading = Math.hypot(facingX, facingY);
        if (!(heading > 0) || !Double.isFinite(heading)) return Optional.empty();
        double unitX = facingX / heading;
        double unitY = facingY / heading;
        Target best = null;
        double bestAlignment = 0;
        double bestDistance = 0;
        for (var target : targets) {
            double dx = target.centerX() - x;
            double dy = target.centerY() - y;
            double distance = Math.hypot(dx, dy);
            if (distance > REACH) continue;
            double alignment = distance == 0 ? 1 : (dx * unitX + dy * unitY) / distance;
            if (alignment < MIN_ALIGNMENT) continue;
            if (best == null || alignment > bestAlignment
                || (alignment == bestAlignment && (distance < bestDistance
                || (distance == bestDistance && target.id().compareTo(best.id()) < 0)))) {
                best = target;
                bestAlignment = alignment;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }
}

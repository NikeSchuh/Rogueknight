package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shared path budget and collision-aware movement for a room's melee-sized enemies. */
public final class EnemyNavigation {
    public static final int RETRY_TICKS = 12;
    private static final double STEP = 1.0; // 60 px/s at 60 Hz.

    public static final class Walker {
        private final long id;
        private final ArrayDeque<Point> route = new ArrayDeque<>();
        private Point position;
        private Point goal;
        private long retryAt;

        public Walker(long id, Point start, Point goal) {
            this.id = id;
            this.position = start;
            this.goal = goal;
        }

        public long id() { return id; }
        public Point position() { return position; }
        public boolean arrived() { return position.equals(goal); }
        public List<Point> waypoints() { return List.copyOf(route); }

        public void displace(FootCollision collision, double dx, double dy) {
            var moved = collision.move(position.x(), position.y(), dx, dy);
            position = new Point(moved.x(), moved.y());
            stop();
        }

        public void stop() {
            route.clear();
            goal = position;
            retryAt = 0;
        }

        public void destination(Point next) {
            if (!GridPathfinder.sameCell(goal, next)) {
                route.clear();
                retryAt = 0;
            }
            goal = next;
        }
    }

    private final FootCollision collision;
    private final GridPathfinder pathfinder;
    private final int repathsPerTick;
    private long tick;
    private int repathsUsed;

    public EnemyNavigation(FootCollision collision, int repathsPerTick) {
        if (repathsPerTick <= 0) throw new IllegalArgumentException("Need a positive path budget");
        this.collision = collision;
        pathfinder = new GridPathfinder(collision);
        this.repathsPerTick = repathsPerTick;
    }

    /** Stable round-robin order prevents the first enemy monopolizing a small shared budget. */
    public void step(List<Walker> walkers) {
        var order = new ArrayList<>(walkers);
        order.sort(Comparator.comparingLong(Walker::id));
        repathsUsed = 0;
        tick++;
        for (int i = 0; i < order.size(); i++) {
            var walker = order.get((int) ((tick - 1 + i) % order.size()));
            if (walker.route.isEmpty() && !walker.arrived() && tick >= walker.retryAt && repathsUsed < repathsPerTick) {
                var path = pathfinder.find(walker.position, walker.goal);
                repathsUsed++;
                walker.route.addAll(path.waypoints());
                if (walker.route.isEmpty()) walker.retryAt = tick + RETRY_TICKS;
            }
            advance(walker, order);
        }
    }

    public int repathsUsed() { return repathsUsed; }

    private void advance(Walker walker, List<Walker> others) {
        var waypoint = walker.route.peek();
        if (waypoint == null) return;
        var from = walker.position;
        // Move one axis at a time, following the same corner sweep used to validate the path.
        double dx = waypoint.x() - from.x();
        double dy = waypoint.y() - from.y();
        if (dx != 0) dy = 0;
        var result = collision.move(from.x(), from.y(), limited(dx), limited(dy));
        var next = new Point(result.x(), result.y());
        if (next.equals(from) && !from.equals(waypoint)) {
            walker.route.clear();
            walker.retryAt = tick + RETRY_TICKS;
            return;
        }
        for (var other : others) {
            if (other != walker && overlaps(next, other.position)) return; // Queue behind the doorway leader.
        }
        walker.position = next;
        if (next.equals(waypoint)) walker.route.remove();
    }

    private static double limited(double delta) {
        return Math.copySign(Math.min(Math.abs(delta), STEP), delta);
    }

    private static boolean overlaps(Point a, Point b) {
        return Math.abs(a.x() - b.x()) < FootCollision.WIDTH && Math.abs(a.y() - b.y()) < FootCollision.HEIGHT;
    }
}

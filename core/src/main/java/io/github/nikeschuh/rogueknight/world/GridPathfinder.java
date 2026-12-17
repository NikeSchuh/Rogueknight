package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;

/** Bounded, deterministic four-way A* over positions that fit the actual swept foot box. */
public final class GridPathfinder {
    public static final int CELL_SIZE = 16;
    public static final int MAX_EXPANDED = 128;
    public static final int MAX_WAYPOINTS = 8;

    public enum Status { COMPLETE, PREFIX, NO_ROUTE }
    public record Path(Status status, List<Point> waypoints, int expanded) {
        public Path { waypoints = List.copyOf(waypoints); }
    }

    private record Cell(int x, int y) {
        Point center() { return new Point(x * CELL_SIZE + CELL_SIZE / 2.0, y * CELL_SIZE + CELL_SIZE / 2.0); }
        int distanceTo(Cell other) { return Math.abs(x - other.x) + Math.abs(y - other.y); }
    }

    private record Node(Cell cell, Node parent, int cost, int estimate, int serial) {}

    private final FootCollision collision;
    private static final int[][] OFFSETS = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};

    public GridPathfinder(FootCollision collision) { this.collision = collision; }

    public Path find(Point from, Point to) {
        if (!collision.canStand(from.x(), from.y()) || !collision.canStand(to.x(), to.y())) {
            return new Path(Status.NO_ROUTE, List.of(), 0);
        }
        if (from.equals(to)) return new Path(Status.COMPLETE, List.of(), 0);
        if (sameCell(from, to) && clear(from, to)) return new Path(Status.COMPLETE, List.of(to), 0);
        Cell start = connector(from, false);
        Cell goal = connector(to, true);
        if (start == null || goal == null) return new Path(Status.NO_ROUTE, List.of(), 0);

        var queue = new PriorityQueue<Node>(Comparator.comparingInt((Node n) -> n.cost() + n.estimate())
            .thenComparingInt(Node::estimate).thenComparingInt(Node::serial));
        var bestCost = new HashMap<Cell, Integer>();
        int serial = 0;
        var origin = new Node(start, null, 0, start.distanceTo(goal), serial++);
        queue.add(origin);
        bestCost.put(start, 0);
        Node closest = origin;
        int expanded = 0;
        while (!queue.isEmpty() && expanded < MAX_EXPANDED) {
            var node = queue.remove();
            if (node.cost() != bestCost.get(node.cell())) continue;
            expanded++;
            if (node.cell().equals(goal)) return path(node, from, to, expanded);
            if (node.estimate() < closest.estimate()) closest = node;
            for (var offset : OFFSETS) {
                var next = new Cell(node.cell().x() + offset[0], node.cell().y() + offset[1]);
                int cost = node.cost() + 1;
                if (cost >= bestCost.getOrDefault(next, Integer.MAX_VALUE)
                    || !clear(node.cell().center(), next.center())) continue;
                bestCost.put(next, cost);
                queue.add(new Node(next, node, cost, next.distanceTo(goal), serial++));
            }
        }
        if (!queue.isEmpty() && closest != origin) return path(closest, from, null, expanded);
        return new Path(Status.NO_ROUTE, List.of(), expanded);
    }

    static boolean sameCell(Point a, Point b) { return cell(a).equals(cell(b)); }

    private static Cell cell(Point p) {
        return new Cell((int) Math.floor(p.x() / CELL_SIZE), (int) Math.floor(p.y() / CELL_SIZE));
    }

    private Cell connector(Point point, boolean ending) {
        var c = cell(point);
        if (ending ? clear(c.center(), point) : clear(point, c.center())) return c;
        for (var offset : OFFSETS) {
            var next = new Cell(c.x() + offset[0], c.y() + offset[1]);
            if (ending ? clear(next.center(), point) : clear(point, next.center())) return next;
        }
        return null;
    }

    private boolean clear(Point from, Point to) {
        if (!collision.canStand(from.x(), from.y()) || !collision.canStand(to.x(), to.y())) return false;
        var moved = collision.move(from.x(), from.y(), to.x() - from.x(), to.y() - from.y());
        return Math.abs(moved.x() - to.x()) < 1e-8 && Math.abs(moved.y() - to.y()) < 1e-8;
    }

    private static Path path(Node node, Point from, Point endpoint, int expanded) {
        var steps = new ArrayList<Point>();
        for (var step = node; step != null; step = step.parent()) steps.add(step.cell().center());
        Collections.reverse(steps);
        if (steps.get(0).equals(from)) steps.remove(0);
        if (endpoint != null && (steps.isEmpty() || !steps.get(steps.size() - 1).equals(endpoint))) steps.add(endpoint);
        if (steps.size() > MAX_WAYPOINTS) return new Path(Status.PREFIX, steps.subList(0, MAX_WAYPOINTS), expanded);
        return new Path(endpoint == null ? Status.PREFIX : Status.COMPLETE, steps, expanded);
    }
}

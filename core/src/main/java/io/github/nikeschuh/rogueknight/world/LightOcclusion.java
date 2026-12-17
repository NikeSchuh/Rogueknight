package io.github.nikeschuh.rogueknight.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Prepares world-fixed shadow geometry from the static collision layer of a room. */
public final class LightOcclusion {
    public record Triangle(float ax, float ay, float bx, float by, float cx, float cy) {}
    public record Prepared(PointLight light, List<Triangle> shadow) {}

    private record Point(double x, double y) {}

    private LightOcclusion() {}

    public static List<Prepared> prepare(List<PointLight> lights, List<RoomMap.Box> solids) {
        var result = new ArrayList<Prepared>();
        for (var light : lights) {
            if (light.intensity() == 0) continue;
            var center = new Point(light.x(), light.y());
            double radius = light.radius();
            var bounds = rectangle(center.x - radius, center.y - radius, center.x + radius, center.y + radius);
            var triangles = new ArrayList<Triangle>();
            boolean embedded = false;
            for (var solid : solids) {
                double left = solid.x(), bottom = solid.y();
                double right = left + solid.width(), top = bottom + solid.height();
                double dx = Math.max(0, Math.max(left - center.x, center.x - right));
                double dy = Math.max(0, Math.max(bottom - center.y, center.y - top));
                if (dx == 0 && dy == 0) {
                    // There is no open ray origin for a light authored inside or on a collider.
                    embedded = true;
                    break;
                }
                if (dx * dx + dy * dy >= radius * radius) continue;
                var edge = rectangle(left, bottom, right, top);
                for (int i = 0; i < edge.size(); i++) {
                    var a = edge.get(i);
                    var b = edge.get((i + 1) % edge.size());
                    if (side(a, b, center) < 0) projectFace(center, a, b, bounds, triangles);
                }
            }
            if (!embedded) result.add(new Prepared(light, List.copyOf(triangles)));
        }
        return List.copyOf(result);
    }

    private static List<Point> rectangle(double left, double bottom, double right, double top) {
        return List.of(new Point(left, bottom), new Point(right, bottom),
            new Point(right, top), new Point(left, top));
    }

    private static void projectFace(Point light, Point a, Point b, List<Point> bounds, List<Triangle> triangles) {
        // A ray is blocked only behind this face and between the two rays through its endpoints.
        // Clipping the wedge to the light square avoids unbounded extrusion near a wall.
        var polygon = clip(clip(clip(bounds, p -> side(a, b, p)), p -> -side(light, a, p)),
            p -> side(light, b, p));
        if (polygon.size() < 3) return;
        var first = polygon.get(0);
        for (int i = 1; i + 1 < polygon.size(); i++) {
            var next = polygon.get(i);
            var last = polygon.get(i + 1);
            if (side(first, next, last) > 0) {
                triangles.add(new Triangle((float) first.x, (float) first.y,
                    (float) next.x, (float) next.y, (float) last.x, (float) last.y));
            }
        }
    }

    private static List<Point> clip(List<Point> polygon, ToDoubleFunction<Point> distance) {
        if (polygon.isEmpty()) return polygon;
        var clipped = new ArrayList<Point>();
        var from = polygon.get(polygon.size() - 1);
        double start = distance.applyAsDouble(from);
        for (var to : polygon) {
            double end = distance.applyAsDouble(to);
            if ((start >= 0) != (end >= 0)) {
                double t = start / (start - end);
                clipped.add(new Point(from.x + t * (to.x - from.x), from.y + t * (to.y - from.y)));
            }
            if (end >= 0) clipped.add(to);
            from = to;
            start = end;
        }
        return clipped;
    }

    private static double side(Point a, Point b, Point p) {
        return (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x);
    }
}

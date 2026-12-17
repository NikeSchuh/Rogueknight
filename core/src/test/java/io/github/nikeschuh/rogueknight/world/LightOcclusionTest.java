package io.github.nikeschuh.rogueknight.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LightOcclusionTest {
    @Test void onlyLightFacingEdgesBlockAndAperturesRemainOpen() {
        var light = new PointLight(0, 0, 100, 1, 1, 1, 1);
        var solids = List.of(new RoomMap.Box(12, -12, 4, 8), new RoomMap.Box(12, 4, 4, 8));
        var shadow = LightOcclusion.prepare(List.of(light), solids).get(0).shadow();
        assertTrue(blocked(shadow, 24, 15));
        assertTrue(blocked(shadow, 24, -15));
        assertFalse(blocked(shadow, 24, 0), "Opening between the colliders must pass light");
        assertFalse(blocked(shadow, 8, 7), "The front of the solid must stay lit");
        assertFalse(blocked(shadow, -24, 15), "Shadows never project toward the emitter");
    }

    @Test void cornerAndOverlappingCollidersMatchRayBoxIntersections() {
        var light = new PointLight(0, 0, 64, 1, 1, 1, 1);
        var solids = List.of(new RoomMap.Box(7, 5, 6, 9), new RoomMap.Box(10, -14, 8, 23),
            new RoomMap.Box(-29, -7, 18, 19), new RoomMap.Box(-4, 9, 6, 8));
        var shadow = LightOcclusion.prepare(List.of(light), solids).get(0).shadow();
        for (int ix = -60; ix <= 60; ix += 2) {
            for (int iy = -60; iy <= 60; iy += 2) {
                double x = ix + .451, y = iy + .529;
                if (Math.hypot(x, y) >= light.radius()) continue;
                assertEquals(solids.stream().anyMatch(box -> rayHits(x, y, box)), blocked(shadow, x, y),
                    () -> "Unexpected visibility at " + x + ", " + y);
            }
        }
    }

    @Test void unrelatedCollidersDoNotAllocateGeometryAndEmbeddedEmittersDoNotLeak() {
        var light = new PointLight(0, 0, 30, 1, 1, 1, 1);
        var away = List.of(new RoomMap.Box(24, 24, 3, 3), new RoomMap.Box(-128, 0, 2, 20));
        assertTrue(LightOcclusion.prepare(List.of(light), away).get(0).shadow().isEmpty());
        assertTrue(LightOcclusion.prepare(List.of(light), List.of(new RoomMap.Box(-4, -4, 8, 8))).isEmpty());
    }

    private static boolean blocked(List<LightOcclusion.Triangle> shadow, double x, double y) {
        return shadow.stream().anyMatch(t -> leftOf(t.ax(), t.ay(), t.bx(), t.by(), x, y)
            && leftOf(t.bx(), t.by(), t.cx(), t.cy(), x, y) && leftOf(t.cx(), t.cy(), t.ax(), t.ay(), x, y));
    }

    private static boolean leftOf(double ax, double ay, double bx, double by, double x, double y) {
        return (bx - ax) * (y - ay) >= (by - ay) * (x - ax);
    }

    private static boolean rayHits(double x, double y, RoomMap.Box solid) {
        double tx1 = solid.x() / x, tx2 = (solid.x() + solid.width()) / x;
        double ty1 = solid.y() / y, ty2 = (solid.y() + solid.height()) / y;
        var enter = Math.max(0, Math.max(Math.min(tx1, tx2), Math.min(ty1, ty2)));
        var exit = Math.min(1, Math.min(Math.max(tx1, tx2), Math.max(ty1, ty2)));
        return enter <= exit;
    }
}

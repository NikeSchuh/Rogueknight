package io.github.nikeschuh.rogueknight.combat;

import com.badlogic.gdx.utils.XmlReader;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Ranges;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static io.github.nikeschuh.rogueknight.combat.EnemyPerception.Signal.*;
import static org.junit.jupiter.api.Assertions.*;

final class EnemyPerceptionTest {
    @Test
    void losesSightBehindTheAuthoredAshwickPillarAndRegainsItAroundTheCorner() throws IOException {
        var walls = ashwickColliders();
        var home = new Point(96, 104);
        var scout = new EnemyPerception(home, new Ranges(112, 68, 128));
        var north = new Point(144, 148);
        var shadow = new Point(144, 104);
        var south = new Point(144, 64);
        assertEquals(SIGHT, scout.sample(home, north, false, walls).signal());
        assertEquals(NONE, scout.sample(home, shadow, false, walls).signal());
        var heard = scout.sample(home, shadow, true, walls);
        assertEquals(HEARING, heard.signal());
        assertEquals(shadow, heard.destination());
        assertEquals(SIGHT, scout.sample(home, south, false, walls).signal());
    }

    @Test
    void hearingRequiresNoiseAndDoesNotExceedItsInclusiveRange() {
        var home = new Point(0, 0);
        var scout = new EnemyPerception(home, new Ranges(100, 40, 120));
        var wall = new Bounds(10, -5, 5, 10);
        assertEquals(HEARING, scout.sample(home, new Point(40, 0), true, List.of(wall)).signal());
        assertEquals(NONE, scout.sample(home, new Point(40.01, 0), true, List.of(wall)).signal());
        assertEquals(NONE, scout.sample(home, new Point(25, 0), false, List.of(wall)).signal());
        assertEquals(SIGHT, scout.sample(home, new Point(100, 0), false, List.of()).signal());
        assertEquals(NONE, scout.sample(home, new Point(100.01, 0), true, List.of()).signal());
    }

    @Test
    void leashRejectsVisibleOrNoisyTargetsAndSendsAnOverextendedEnemyHome() {
        var home = new Point(0, 0);
        var scout = new EnemyPerception(home, new Ranges(100, 60, 120));
        var patrolling = new Point(110, 0);
        assertEquals(SIGHT, scout.sample(patrolling, new Point(120, 0), true, List.of()).signal());
        var returns = scout.sample(patrolling, new Point(120.01, 0), true, List.of());
        assertEquals(RETURN_HOME, returns.signal());
        assertEquals(home, returns.destination());
        assertEquals(RETURN_HOME, scout.sample(new Point(121, 0), new Point(100, 0), true, List.of()).signal());
        assertEquals(NONE, scout.sample(home, new Point(121, 0), true, List.of()).signal());
    }

    private List<Bounds> ashwickColliders() throws IOException {
        var boxes = new ArrayList<Bounds>();
        try (var source = getClass().getResourceAsStream("/maps/ashwick-entry.tmx")) {
            assertNotNull(source);
            var map = new XmlReader().parse(source);
            int roomHeight = map.getIntAttribute("height") * map.getIntAttribute("tileheight");
            for (var layer : map.getChildrenByName("objectgroup")) {
                if (!"collision".equals(layer.getAttribute("name"))) continue;
                for (var object : layer.getChildrenByName("object")) {
                    int h = object.getIntAttribute("height");
                    boxes.add(new Bounds(object.getIntAttribute("x"), roomHeight - object.getIntAttribute("y") - h,
                        object.getIntAttribute("width"), h));
                }
            }
        }
        assertFalse(boxes.isEmpty());
        return boxes;
    }
}

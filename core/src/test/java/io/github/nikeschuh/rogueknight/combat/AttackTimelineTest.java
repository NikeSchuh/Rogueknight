package io.github.nikeschuh.rogueknight.combat;

import com.badlogic.gdx.Gdx;
import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.combat.AttackTimeline.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

final class AttackTimelineTest {
    @Test
    void simulationFiresStrikeExactlyOnceWithoutGraphicsEvenWhenStepSkipsStrikeFrame() {
        assertNull(Gdx.app);
        assertNull(Gdx.graphics);
        assertNull(Gdx.gl);
        var attack = new AttackTimeline(120, 35, 100);

        assertEquals(TELL, attack.phase());
        assertFalse(attack.advance(119));
        assertEquals(TELL, attack.phase());
        assertTrue(attack.advance(40));
        assertEquals(RECOVER, attack.phase());
        assertFalse(attack.advance(96));
        assertEquals(COMPLETE, attack.phase());
        assertFalse(attack.advance(1000));

        assertNull(Gdx.app);
        assertNull(Gdx.graphics);
        assertNull(Gdx.gl);
    }
}

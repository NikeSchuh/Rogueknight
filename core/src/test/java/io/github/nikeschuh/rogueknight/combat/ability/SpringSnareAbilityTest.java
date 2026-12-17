package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SpringSnareAbilityTest {
    private static final Bounds ROOM = new Bounds(0, 0, 160, 96);
    private static final Point ROWAN = new Point(32, 48);
    private static final Point CENTER = new Point(56, 48);
    private static final List<Bounds> CLEAR = List.of();
    private static final List<Target> EMPTY = List.of();

    @Test
    void placementRejectsSolidBlockedOutOfRoomAndExcessDevices() {
        var traps = new SpringSnareAbility();
        var owner = owner(10);
        assertFalse(traps.place(ROWAN, new Point(8, 48), ROOM, CLEAR, owner));
        assertFalse(traps.place(ROWAN, new Point(100, 48), ROOM, CLEAR, owner));
        assertFalse(traps.place(ROWAN, CENTER, ROOM, List.of(new Bounds(55, 47, 2, 2)), owner));
        assertFalse(traps.place(ROWAN, CENTER, ROOM, List.of(new Bounds(39, 43, 2, 10)), owner));
        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner));
        assertFalse(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner));
        assertTrue(traps.place(ROWAN, new Point(76, 48), ROOM, CLEAR, owner));
        assertFalse(traps.place(ROWAN, new Point(92, 48), ROOM, CLEAR, owner));
        assertEquals(SpringSnareAbility.MAX_ACTIVE, traps.active().size());
        var footprint = traps.active().get(0);
        assertEquals(CENTER, footprint.center());
        assertTrue(footprint.contains(68, 48));
        assertFalse(footprint.contains(68.01, 48));
        assertThrows(UnsupportedOperationException.class, () -> traps.active().clear());
    }

    @Test
    void sameFootprintDeterminesWhetherHostileTriggers() {
        var traps = new SpringSnareAbility();
        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner(10)));
        var outside = target(2, Faction.ENEMY, new Point(68.01, 48));
        var edge = target(3, Faction.ENEMY, new Point(68, 48));
        assertTrue(traps.step(List.of(outside), CLEAR).isEmpty());
        assertTrue(traps.step(List.of(edge), List.of(new Bounds(64, 46, 1, 4))).isEmpty());
        var hit = assertSingle(traps.step(List.of(edge), CLEAR));
        assertEquals(3L, hit.hit().targetId());
    }

    @Test
    void oneHostileHitUsesTechAndConsumesTrapWithoutHittingAllies() {
        var traps = new SpringSnareAbility();
        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner(10)));
        var ally = target(1, Faction.PLAYER, CENTER);
        var neutral = target(2, Faction.NEUTRAL, CENTER);
        var firstHostile = target(3, Faction.ENEMY, CENTER);
        var secondHostile = target(4, Faction.ENEMY, CENTER);
        assertTrue(traps.step(List.of(ally, neutral), CLEAR).isEmpty());
        var hit = assertSingle(traps.step(List.of(secondHostile, firstHostile, ally, firstHostile), CLEAR));
        assertEquals(3L, hit.hit().targetId());
        assertEquals(Channel.PHYSICAL, hit.hit().channel());
        assertEquals(13, hit.hit().healthLost());
        assertEquals(87, firstHostile.health().current());
        assertEquals(100, secondHostile.health().current());
        assertEquals(100, ally.health().current());
        assertEquals(100, neutral.health().current());
        assertTrue(traps.step(List.of(firstHostile), CLEAR).isEmpty());

        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner(20)));
        assertEquals(21, assertSingle(traps.step(List.of(secondHostile), CLEAR)).hit().healthLost());
    }

    @Test
    void expiresByTickAndRoomResetDropsArmedTraps() {
        var traps = new SpringSnareAbility();
        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner(10)));
        for (int i = 1; i < SpringSnareAbility.LIFETIME_TICKS; i++) {
            assertTrue(traps.step(EMPTY, CLEAR).isEmpty());
        }
        assertEquals(1, traps.active().size());
        traps.step(EMPTY, CLEAR);
        assertTrue(traps.active().isEmpty());

        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner(10)));
        traps.clear();
        var enemy = target(2, Faction.ENEMY, CENTER);
        assertTrue(traps.active().isEmpty());
        assertTrue(traps.step(List.of(enemy), CLEAR).isEmpty());
        assertEquals(100, enemy.health().current());
        assertTrue(traps.place(ROWAN, CENTER, ROOM, CLEAR, owner(10)));
    }

    private static Attacker owner(int tech) {
        return new Attacker(1, Faction.PLAYER, new Values(10, 10, 10, tech));
    }

    private static Target target(long id, Faction faction, Point point) {
        return new Target(id, faction, new Bounds(point.x() - 2, point.y() - 2, 4, 4),
            new ResourcePool(100), new Defense(0, Map.of()));
    }

    private static SpringSnareAbility.Triggered assertSingle(List<SpringSnareAbility.Triggered> triggers) {
        assertEquals(1, triggers.size());
        return triggers.get(0);
    }
}

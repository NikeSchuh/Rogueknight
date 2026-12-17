package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.FAITH;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.ROWAN_BASE;
import static io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel.*;
import static org.junit.jupiter.api.Assertions.*;

final class DamageChannelTest {
    @Test
    void theSameFireHitIsWeakerAgainstResistanceAndStrongerAgainstVulnerability() {
        var sameHit = new Profile(FIRE, 30, Map.of(FAITH, 1.0));
        var resistant = new Defense(100, Map.of(FIRE, 50));
        var vulnerable = new Defense(100, Map.of(FIRE, -50));
        assertEquals(20, DamageFormula.resolve(sameHit, ROWAN_BASE, resistant));
        assertEquals(40, DamageFormula.resolve(sameHit, ROWAN_BASE, 100));
        assertEquals(60, DamageFormula.resolve(sameHit, ROWAN_BASE, vulnerable));
    }

    @Test
    void eachOfTheFourChannelsUsesItsOwnDefenseAndOnlyPhysicalUsesArmor() {
        var defense = new Defense(100, Map.of(PHYSICAL, 25, FIRE, 50, FROST, -25, SACRED, -75));
        assertEquals(30, DamageFormula.resolve(new Profile(80, Map.of()), ROWAN_BASE, defense));
        assertEquals(40, DamageFormula.resolve(new Profile(FIRE, 80, Map.of()), ROWAN_BASE, defense));
        assertEquals(100, DamageFormula.resolve(new Profile(FROST, 80, Map.of()), ROWAN_BASE, defense));
        assertEquals(140, DamageFormula.resolve(new Profile(SACRED, 80, Map.of()), ROWAN_BASE, defense));
        assertEquals(80, DamageFormula.resolve(new Profile(SACRED, 80, Map.of()), ROWAN_BASE,
            new Defense(100, Map.of(FIRE, -50))));
    }

    @Test
    void signedDefenseBoundsPreserveTheMinimumAndSnapshotTheTarget() {
        var resistance = new EnumMap<Channel, Integer>(Channel.class);
        resistance.put(PHYSICAL, 75);
        var defense = new Defense(300, resistance);
        resistance.put(PHYSICAL, -100);
        assertEquals(1, DamageFormula.resolve(new Profile(1, Map.of()), ROWAN_BASE, defense));
        assertEquals(0, DamageFormula.resolve(new Profile(0, Map.of()), ROWAN_BASE, defense));
        assertEquals(20, DamageFormula.resolve(new Profile(FROST, 10, Map.of()),
            ROWAN_BASE, new Defense(0, Map.of(FROST, -100))));
        assertThrows(IllegalArgumentException.class, () -> new Defense(0, Map.of(SACRED, 76)));
        assertThrows(IllegalArgumentException.class, () -> new Defense(0, Map.of(SACRED, -101)));
    }
}

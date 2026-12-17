package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import io.github.nikeschuh.rogueknight.combat.DamageFormula;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityData.TargetMode;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class AbilityCatalogTest {
    private static final ContentId SWORD = new ContentId("rogueknight:ability/short-sword");
    private static final ContentId CLIP = new ContentId("rogueknight:clip/rowan-slash");
    private static final Timing TIMING = new Timing(11, 6, 11);
    private static final String VALID = """
        {
          "id": "rogueknight:ability/short-sword",
          "name": "Short Sword",
          "cost": {"focus": 0, "stamina": 18},
          "targeting": {"mode": "aim_arc", "range": 36, "halfAngleDegrees": 55},
          "damage": {"channel": "physical", "base": 10, "coefficients": {"vitality": 0.6, "agility": 0.8}},
          "actionClip": "rogueknight:clip/rowan-slash",
          "timing": {"startupTicks": 11, "activeTicks": 6, "recoveryTicks": 11},
          "cooldownTicks": 28
        }
        """;

    @Test void bundledShortSwordMatchesItsAuthoredClipAndCurrentCombatData() {
        var catalog = AbilityCatalog.loadBundled();
        var sword = catalog.require(SWORD);
        assertEquals(1, catalog.size());
        assertEquals(new Cost(0, 18), sword.cost());
        assertEquals(new AbilityData.Targeting(TargetMode.AIM_ARC, 36, 55), sword.targeting());
        assertEquals(CLIP, sword.actionClip());
        assertEquals(TIMING, sword.timing());
        assertEquals(28, sword.totalTicks());
        assertEquals(sword.totalTicks(), sword.cooldownTicks());
        assertEquals(Channel.PHYSICAL, sword.damage().channel());
        assertEquals(Map.of(Attribute.VITALITY, 0.6, Attribute.AGILITY, 0.8), sword.damage().coefficients());
        assertEquals(24, DamageFormula.resolve(sword.damage(), CombatAttributes.ROWAN_BASE, 0));
        assertEquals(sword, AbilityCatalog.load("fixture.json", "[" + VALID + "]", Map.of(CLIP, TIMING)).require(SWORD));
    }

    @Test void rejectsUnknownDamageChannelsAndAttributesWithSourceAndId() {
        assertInvalid(VALID.replace("physical", "poison"), "unknown damage channel 'poison'");
        assertInvalid(VALID.replace("vitality", "charisma"), "unknown damage attribute 'charisma'");
        assertInvalid(VALID.replace("agility\": 0.8", "agility\": -1"), "Coefficient for AGILITY");
    }

    @Test void rejectsImpossibleTimingsAndUnresolvableClipLinks() {
        assertInvalid(VALID.replace("\"activeTicks\": 6", "\"activeTicks\": 0"), "at least one tick");
        assertInvalid(VALID.replace("\"activeTicks\": 6", "\"activeTicks\": 2147483647"), "too long");
        assertInvalid(VALID.replace("\"recoveryTicks\": 11", "\"recoveryTicks\": 12"), "does not match actionClip");
        assertInvalid(VALID.replace("\"cooldownTicks\": 28", "\"cooldownTicks\": 27"), "cannot be shorter");
        assertInvalid(VALID.replace("clip/rowan-slash", "clip/no-frame"), "unknown actionClip");
    }

    @Test void rejectsBadCostsTargetingAndDuplicateRecords() {
        assertInvalid(VALID.replace("\"stamina\": 18", "\"stamina\": -1"), "stamina must be");
        assertInvalid(VALID.replace("\"stamina\": 18", "\"stamina\": 18.5"), "stamina must be");
        assertInvalid(VALID.replace("\"range\": 36", "\"range\": 0"), "range must be");
        assertInvalid(VALID.replace("\"halfAngleDegrees\": 55", "\"halfAngleDegrees\": 95"), "halfAngleDegrees must be");
        assertInvalid(VALID.replace("aim_arc", "target_point"), "halfAngleDegrees must be");
        assertInvalid(VALID + "," + VALID, "duplicate ability id");
    }

    private static void assertInvalid(String records, String problem) {
        var error = assertThrows(IllegalArgumentException.class, () ->
            AbilityCatalog.load("fixture.json", "[" + records + "]", Map.of(CLIP, TIMING)));
        assertTrue(error.getMessage().contains("fixture.json record #"), error.getMessage());
        assertTrue(error.getMessage().contains("rogueknight:ability/short-sword"), error.getMessage());
        assertTrue(error.getMessage().contains(problem), error.getMessage());
    }
}

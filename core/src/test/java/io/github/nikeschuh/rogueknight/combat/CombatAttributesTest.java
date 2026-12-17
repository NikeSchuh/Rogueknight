package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.*;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind.*;
import static org.junit.jupiter.api.Assertions.*;

final class CombatAttributesTest {
    private static final Source BOOTS = new Source(EQUIPMENT, new ContentId("rogueknight:slot/boots"));
    private static final Source DEVOTION = new Source(PASSIVE, new ContentId("rogueknight:passive/devotion"));

    @Test
    void rowanStartsWithFourBaseValuesAndNoModifiers() {
        var attributes = CombatAttributes.forRowan();
        assertEquals(new Values(10, 10, 10, 10), attributes.base());
        assertEquals(attributes.base(), attributes.effective());
        assertFalse(attributes.remove(BOOTS));
    }

    @Test
    void removingTheSameModifierTwiceLeavesOtherSourcesAndBaselineIntact() {
        var attributes = CombatAttributes.forRowan();
        attributes.put(BOOTS, Map.of(VITALITY, 4, AGILITY, -2, TECH, 1));
        attributes.put(DEVOTION, Map.of(VITALITY, 2, FAITH, 6));
        assertEquals(new Values(16, 8, 16, 11), attributes.effective());

        assertTrue(attributes.remove(BOOTS));
        var afterRemoval = attributes.effective();
        assertEquals(new Values(12, 10, 16, 10), afterRemoval);
        assertFalse(attributes.remove(BOOTS));
        assertEquals(afterRemoval, attributes.effective());
        assertTrue(attributes.remove(DEVOTION));
        assertEquals(attributes.base(), attributes.effective());
    }

    @Test
    void replacingOneSourceDoesNotStackOrAffectAnotherKindWithSameId() {
        var attributes = CombatAttributes.forRowan();
        var sameIdPassive = new Source(PASSIVE, BOOTS.id());
        attributes.put(BOOTS, Map.of(AGILITY, 4, FAITH, 1));
        attributes.put(sameIdPassive, Map.of(AGILITY, 2));
        attributes.put(BOOTS, Map.of(AGILITY, 1));
        assertEquals(13, attributes.value(AGILITY));
        assertEquals(10, attributes.value(FAITH));
        assertTrue(attributes.remove(BOOTS));
        assertEquals(12, attributes.value(AGILITY));
    }

    @Test
    void signedSourcesAreSummedBeforeClampingAndAreDefensivelyCopied() {
        var attributes = CombatAttributes.forRowan();
        var equipment = new EnumMap<Attribute, Integer>(Attribute.class);
        equipment.put(TECH, -20);
        attributes.put(BOOTS, equipment);
        equipment.put(TECH, 100);
        assertEquals(0, attributes.value(TECH));
        attributes.put(DEVOTION, Map.of(TECH, 12, FAITH, Integer.MAX_VALUE));
        assertEquals(2, attributes.value(TECH));
        assertEquals(Integer.MAX_VALUE, attributes.value(FAITH));
        assertThrows(IllegalArgumentException.class, () -> new Values(-1, 0, 0, 0));
    }
}

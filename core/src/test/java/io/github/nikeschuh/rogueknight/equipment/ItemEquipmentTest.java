package io.github.nikeschuh.rogueknight.equipment;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.combat.DamageFormula;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Rarity;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Slot;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ItemEquipmentTest {
    private static final UUID FIRST = UUID.fromString("38cde28d-89ee-4803-ac9f-398462e33fd8");
    private static final UUID SECOND = UUID.fromString("38cde28d-89ee-4803-ac9f-398462e33fd9");
    private static final ContentId FORGE_BLADE = new ContentId("rogueknight:item/ashwick-forge-blade");

    @Test
    void bundledWeaponHasTypedRequirementsAndDualScaling() {
        var template = ItemCatalog.loadBundled().require(FORGE_BLADE);
        var properties = template.properties();
        assertEquals(3, properties.level());
        assertEquals(Rarity.UNCOMMON, properties.rarity());
        assertEquals(Slot.MAIN_HAND, properties.slot());
        assertTrue(properties.meetsRequirements(new Values(8, 7, 0, 0)));
        assertFalse(properties.meetsRequirements(new Values(7, 20, 0, 0)));
        assertFalse(properties.meetsRequirements(new Values(20, 6, 0, 0)));
        var hit = DamageFormula.breakdown(properties.damage().orElseThrow(), new Values(10, 10, 0, 0),
            new DamageFormula.Defense(0, Map.of()));
        assertEquals(27, hit.damage());
        assertEquals(Map.of(Attribute.VITALITY, 6.0, Attribute.AGILITY, 9.0), hit.scaling());
    }

    @Test
    void saveRoundTripRetainsResolvedWeaponNotCurrentTemplateOrAnotherInstance() {
        var template = ItemCatalog.loadBundled().require(FORGE_BLADE);
        var first = template.instantiate(FIRST);
        var second = template.instantiate(SECOND);
        assertNotEquals(first.instanceId(), second.instanceId());
        var rolled = new ItemInstance(FIRST, template.id(), new ItemProperties("Ashwick Forge Blade", Rarity.RARE, 5,
            Slot.MAIN_HAND, Map.of(Attribute.AGILITY, 11, Attribute.VITALITY, 4),
            Optional.of(new Profile(Channel.FROST, 12.125, Map.of(Attribute.AGILITY, 0.3125, Attribute.FAITH, 1.25)))));
        var saved = ItemCodec.encode(rolled);
        var restored = ItemCodec.decode(saved);
        assertEquals(rolled, restored);
        assertNotEquals(template.properties(), restored.properties());
        assertEquals(saved, ItemCodec.encode(restored));
    }

    @Test
    void armourWithNoDamageProfileRoundTrips() {
        var armour = new ItemTemplate(new ContentId("rogueknight:item/travel-coat"),
            new ItemProperties("Travel Coat", Rarity.COMMON, 1, Slot.CHEST, Map.of(), Optional.empty()))
            .instantiate(FIRST);
        assertEquals(armour, ItemCodec.decode(ItemCodec.encode(armour)));
    }

    @Test
    void catalogReportsMalformedAndDuplicateRecordsWithLocation() {
        var valid = """
            {"id":"rogueknight:item/knife","properties":{"name":"Knife","rarity":"common","level":1,
            "slot":"main_hand","requirements":{"agility":2}}}
            """;
        var first = assertThrows(IllegalArgumentException.class, () -> ItemCatalog.load("fixture.json",
            "[" + valid.replace("agility", "luck") + "]"));
        assertTrue(first.getMessage().contains("fixture.json record #1 'rogueknight:item/knife'"));
        assertTrue(first.getMessage().contains("unknown requirement attribute 'luck'"));
        var duplicate = assertThrows(IllegalArgumentException.class, () -> ItemCatalog.load("fixture.json",
            "[" + valid + "," + valid + "]"));
        assertTrue(duplicate.getMessage().contains("record #2"));
        assertTrue(duplicate.getMessage().contains("duplicate template ID"));
    }

    @Test
    void saveRejectsFutureVersionAndNonCanonicalInstanceIdentity() {
        String encoded = ItemCodec.encode(ItemCatalog.loadBundled().require(FORGE_BLADE).instantiate(FIRST));
        var future = encoded.replaceAll("\"version\"\\s*:\\s*1", "\"version\":2");
        assertNotEquals(encoded, future);
        assertEquals("Unsupported item instance version 2",
            assertThrows(IllegalArgumentException.class, () -> ItemCodec.decode(future)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> ItemCodec.decode(encoded.replace(FIRST.toString(), "1-1-1-1-1")));
    }
}

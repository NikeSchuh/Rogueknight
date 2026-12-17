package io.github.nikeschuh.rogueknight.ui;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ResourceReadoutTest {
    @Test
    void modifiersUpdateBothReadoutsAndFillWithoutGrantingFreeHealthOrFocus() {
        var attrs = CombatAttributes.forRowan();
        var resources = new CombatResources(DerivedCombatStats.from(attrs.effective()));
        var source = new Source(SourceKind.EQUIPMENT, new ContentId("test:equipment/charm"));
        attrs.put(source, Map.of(Attribute.VITALITY, 4, Attribute.FAITH, 5));
        resources.syncCapacity(DerivedCombatStats.from(attrs.effective()));
        var hp = ResourceReadout.from(resources.health());
        var focus = ResourceReadout.from(resources.focus());
        assertEquals("100/120", hp.label());
        assertEquals("60/75", focus.label());
        assertEquals(70, ResourceStrip.fillWidth(84, hp.current(), hp.maximum()));
        assertEquals(67, ResourceStrip.fillWidth(84, focus.current(), focus.maximum()));

        resources.health().recover(20);
        resources.focus().recover(15);
        attrs.remove(source);
        resources.syncCapacity(DerivedCombatStats.from(attrs.effective()));
        assertEquals("100/100", ResourceReadout.from(resources.health()).label());
        assertEquals("60/60", ResourceReadout.from(resources.focus()).label());
    }

    @Test
    void staminaReadoutUsesCurrentPoolEvenIfCapacityChanges() {
        var attrs = CombatAttributes.forRowan();
        var resources = new CombatResources(DerivedCombatStats.from(attrs.effective()));
        assertEquals(CombatResources.Payment.PAID, resources.tryPay(new CombatResources.Cost(0, 25)));
        assertEquals("75/100", ResourceReadout.from(resources.stamina()).label());
        resources.stamina().resize(80);
        assertEquals("75/80", ResourceReadout.from(resources.stamina()).label());
    }
}

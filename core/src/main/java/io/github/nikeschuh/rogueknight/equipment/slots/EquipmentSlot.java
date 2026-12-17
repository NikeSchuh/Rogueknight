package io.github.nikeschuh.rogueknight.equipment.slots;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.equipment.ItemProperties.Slot;

import java.util.Objects;

/** Persisted position IDs are independent of menu order and an item's equipment category. */
public enum EquipmentSlot {
    HELMET("helmet", "Helmet", Slot.HEAD),
    CHEST("chest", "Chest", Slot.CHEST),
    BOOTS("boots", "Boots", Slot.FEET),
    LEGGINGS("leggings", "Leggings", Slot.LEGS),
    WEAPON("weapon", "Weapon", Slot.MAIN_HAND),
    RING_1("ring-1", "Ring 1", Slot.RING),
    RING_2("ring-2", "Ring 2", Slot.RING);

    private final ContentId id;
    private final String label;
    private final Slot category;

    EquipmentSlot(String suffix, String label, Slot category) {
        this.id = new ContentId("rogueknight:slot/" + suffix);
        this.label = label;
        this.category = category;
    }

    public ContentId id() { return id; }
    public String label() { return label; }
    public Slot category() { return category; }

    public boolean accepts(Slot candidate) {
        return category == Objects.requireNonNull(candidate, "item category");
    }

    public static EquipmentSlot fromId(ContentId id) {
        for (var slot : values()) if (slot.id.equals(id)) return slot;
        throw new IllegalArgumentException("Unknown equipment slot " + id);
    }
}

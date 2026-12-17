package io.github.nikeschuh.rogueknight.equipment;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Objects;
import java.util.UUID;

/** Catalog definition, shared by any number of unique item instances. */
public record ItemTemplate(ContentId id, ItemProperties properties) {
    public ItemTemplate {
        Objects.requireNonNull(id, "template ID");
        Objects.requireNonNull(properties, "properties");
    }

    /** The caller supplies an ID; loot generation, not save/loading, owns item creation. */
    public ItemInstance instantiate(UUID instanceId) {
        return new ItemInstance(instanceId, id, properties);
    }
}

package io.github.nikeschuh.rogueknight.equipment;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Objects;
import java.util.UUID;

/** A unique item carrying its resolved properties, independent of future template changes. */
public record ItemInstance(UUID instanceId, ContentId templateId, ItemProperties properties) {
    public ItemInstance {
        Objects.requireNonNull(instanceId, "instance ID");
        Objects.requireNonNull(templateId, "template ID");
        Objects.requireNonNull(properties, "properties");
    }
}

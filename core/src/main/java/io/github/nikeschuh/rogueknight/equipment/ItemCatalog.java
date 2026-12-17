package io.github.nikeschuh.rogueknight.equipment;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Typed item templates loaded by stable, namespaced content IDs. */
public final class ItemCatalog {
    private static final String BUNDLED = "content/items.json";
    private final Map<ContentId, ItemTemplate> templates;

    private ItemCatalog(Map<ContentId, ItemTemplate> templates) {
        this.templates = Map.copyOf(templates);
    }

    public static ItemCatalog loadBundled() {
        try (var stream = ItemCatalog.class.getClassLoader().getResourceAsStream(BUNDLED)) {
            if (stream == null) throw new IllegalArgumentException(BUNDLED + ": missing item template resource");
            return load(BUNDLED, new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException error) {
            throw new IllegalArgumentException(BUNDLED + ": could not read item templates", error);
        }
    }

    public static ItemCatalog load(String source, String json) {
        var root = ItemJson.parse(source, json);
        if (root == null || !root.isArray()) throw new IllegalArgumentException(source + ": expected array of item templates");
        var templates = new LinkedHashMap<ContentId, ItemTemplate>();
        int index = 0;
        for (var entry : root) {
            var idValue = entry.isObject() ? entry.get("id") : null;
            var where = source + " record #" + (++index)
                + (idValue != null && idValue.isString() ? " '" + idValue.asString() + "'" : "");
            try {
                ItemJson.fields(entry, "template", Set.of("id", "properties"), Set.of());
                var id = new ContentId(ItemJson.string(idValue, "id"));
                var template = new ItemTemplate(id, ItemJson.properties(entry.get("properties")));
                if (templates.putIfAbsent(id, template) != null) throw new IllegalArgumentException("duplicate template ID");
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException(where + ": " + error.getMessage(), error);
            }
        }
        return new ItemCatalog(templates);
    }

    public int size() { return templates.size(); }
    public Optional<ItemTemplate> find(ContentId id) { return Optional.ofNullable(templates.get(id)); }
    public ItemTemplate require(ContentId id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown item template '" + id + "'"));
    }
}

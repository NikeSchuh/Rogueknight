package io.github.nikeschuh.rogueknight.equipment;

import com.badlogic.gdx.utils.JsonWriter;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Versioned, lossless JSON boundary for a single resolved instance; no catalog or RNG on read. */
public final class ItemCodec {
    private static final int VERSION = 1;

    private ItemCodec() {}

    public static String encode(ItemInstance item) {
        var buffer = new StringWriter();
        try (var json = new JsonWriter(buffer)) {
            json.setOutputType(JsonWriter.OutputType.json);
            var p = item.properties();
            json.object().set("version", VERSION).set("instanceId", item.instanceId().toString())
                .set("templateId", item.templateId().value());
            json.object("properties").set("name", p.name()).set("rarity", label(p.rarity()))
                .set("level", p.level()).set("slot", label(p.slot())).object("requirements");
            for (var stat : Attribute.values()) {
                if (p.requirements().containsKey(stat)) json.set(label(stat), p.requirements().get(stat));
            }
            json.pop();
            if (!p.bonuses().isEmpty()) {
                json.object("bonuses");
                for (var stat : Attribute.values()) {
                    if (p.bonuses().containsKey(stat)) json.set(label(stat), p.bonuses().get(stat));
                }
                json.pop();
            }
            if (p.damage().isPresent()) {
                var damage = p.damage().orElseThrow();
                json.object("damage").set("channel", label(damage.channel())).set("base", damage.base()).object("coefficients");
                for (var stat : Attribute.values()) {
                    if (damage.coefficients().containsKey(stat)) json.set(label(stat), damage.coefficients().get(stat));
                }
                json.pop().pop();
            }
            json.pop().pop();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        return buffer + "\n";
    }

    public static ItemInstance decode(String json) {
        var root = ItemJson.parse("item instance", json);
        ItemJson.fields(root, "item instance", Set.of("version", "instanceId", "templateId", "properties"), Set.of());
        int version = ItemJson.integer(root.get("version"), "version");
        if (version != VERSION) throw new IllegalArgumentException("Unsupported item instance version " + version);
        var text = ItemJson.string(root.get("instanceId"), "instanceId");
        var id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("instanceId must be a canonical UUID");
        return new ItemInstance(id, new ContentId(ItemJson.string(root.get("templateId"), "templateId")),
            ItemJson.properties(root.get("properties")));
    }

    private static String label(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
}

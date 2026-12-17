package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.TrainingDummy;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.List;
import java.util.Locale;
import java.util.Map;

final class TrainingCourtyard {
    private static final long DUMMY_ID = 40;
    private final TrainingDummy dummy;
    private final RoomMap.Box resetPost;

    TrainingCourtyard(RoomMap room) {
        var anchor = room.spawns().get("training-dummy");
        if (anchor == null) throw new IllegalArgumentException("Missing training-dummy spawn in " + room.title());
        resetPost = room.interactables().stream().filter(target -> target.id().equals("dummy-reset"))
            .findFirst().orElseThrow().bounds();
        var props = room.map().getProperties();
        var defense = new Defense(props.get("dummyArmor", 0, Integer.class), Map.of(
            Channel.PHYSICAL, props.get("dummyPhysical", 0, Integer.class),
            Channel.FIRE, props.get("dummyFire", 0, Integer.class),
            Channel.FROST, props.get("dummyFrost", 0, Integer.class),
            Channel.SACRED, props.get("dummySacred", 0, Integer.class)));
        dummy = new TrainingDummy(DUMMY_ID, new Bounds(anchor.x() - 6, anchor.y() - 6, 12, 12),
            props.get("dummyHealth", 150, Integer.class), defense);
    }

    TrainingDummy dummy() { return dummy; }

    String interact(String id) {
        return switch (id) {
            case "dummy-tune" -> {
                dummy.cycleDefense();
                yield "Dummy defense changed";
            }
            case "dummy-reset" -> {
                dummy.reset();
                yield "Dummy reset";
            }
            default -> null;
        };
    }

    void world(SpriteBatch batch, Texture pixel, boolean flashing) {
        CombatPreview.dummies(batch, pixel, List.of(dummy.target()), id -> flashing);
        float x = resetPost.x() + resetPost.width() / 2;
        float y = resetPost.y() + resetPost.height() / 2;
        batch.begin();
        batch.setColor(.19f, .29f, .32f, 1);
        batch.draw(pixel, x - 5, y - 5, 10, 10);
        batch.setColor(.52f, .88f, .88f, 1);
        batch.draw(pixel, x - 3, y - 2, 6, 2);
        batch.draw(pixel, x - 1, y - 4, 2, 6);
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    void hud(SpriteBatch batch, BitmapFont font, Texture pixel, int width, int height) {
        float x = Math.max(12, width - 318);
        float y = height - 122;
        batch.setColor(.08f, .11f, .12f, .93f);
        batch.draw(pixel, x, y - 134, Math.min(302, width - x), 148);
        batch.setColor(1, 1, 1, 1);
        x += 11;
        font.setColor(.67f, .90f, .93f, 1);
        font.draw(batch, "Training dummy | " + modeLabel(), x, y);
        font.setColor(1, 1, 1, 1);
        var defense = dummy.defense();
        font.draw(batch, "HP %d/%d  |  Armor %d  |  Physical %+d%%".formatted(
            dummy.health().current(), dummy.health().capacity(), defense.armor(), defense.resistanceFor(Channel.PHYSICAL)),
            x, y - 20);
        font.draw(batch, "Fire %+d%%  Frost %+d%%  Sacred %+d%%".formatted(defense.resistanceFor(Channel.FIRE),
            defense.resistanceFor(Channel.FROST), defense.resistanceFor(Channel.SACRED)), x, y - 38);
        var last = dummy.lastHit();
        if (last == null) {
            font.draw(batch, "Last hit: none", x, y - 63);
            return;
        }
        var detail = last.breakdown();
        font.draw(batch, "Last hit: %s  |  %d HP lost".formatted(detail.channel(), last.hit().healthLost()), x, y - 61);
        font.draw(batch, String.format(Locale.ROOT, "Base %.1f  |  Raw %.1f  |  Final %d",
            detail.base(), detail.raw(), detail.damage()), x, y - 79);
        var scaling = detail.scaling();
        font.draw(batch, String.format(Locale.ROOT, "VIT +%.1f  AGI +%.1f  FAI +%.1f  TECH +%.1f",
            scaling.getOrDefault(Attribute.VITALITY, 0.0), scaling.getOrDefault(Attribute.AGILITY, 0.0),
            scaling.getOrDefault(Attribute.FAITH, 0.0), scaling.getOrDefault(Attribute.TECH, 0.0)), x, y - 96);
        font.draw(batch, String.format(Locale.ROOT, "Armor reduction %.0f%%  |  Channel %+d%%",
            detail.armorReduction() * 100, detail.resistancePercent()), x, y - 113);
    }

    private String modeLabel() {
        return switch (dummy.mode()) {
            case CONFIGURED -> "Configured";
            case ARMORED -> "Armored";
            case VULNERABLE -> "Vulnerable";
        };
    }
}

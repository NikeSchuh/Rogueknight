package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.save.SaveNotice;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class SaveSlotMenu {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm 'UTC'", Locale.ROOT)
        .withZone(ZoneOffset.UTC);

    private SaveSlotMenu() {}

    private static float left(int width) { return Math.max(12, (width - 718) / 2f); }

    public static boolean deleteHit(int width, int mouseX) {
        float right = width - left(width);
        return mouseX >= right - 94 && mouseX < right - 9;
    }

    public static int rowAt(int width, int mouseX, int mouseY) {
        float left = left(width);
        int dy = mouseY - 109;
        int row = dy / 64;
        return mouseX >= left && mouseX < width - left && dy >= 0 && row < SaveSlots.COUNT && dy % 64 < 54
            ? row : -1;
    }

    public static void draw(SpriteBatch batch, Skin skin, GameAssets assets, int width, int height,
                            List<SaveSlots.Summary> slots, int selected, boolean creating, SaveNotice override) {
        var font = skin.getFont("small");
        var heading = skin.getFont("value");
        float left = left(width);
        float panelWidth = width - 2 * left;
        float top = height - 33;
        float bottom = Math.max(5, height - 382);
        skin.getDrawable("menu-scrim").draw(batch, left - 10, bottom, panelWidth + 20, height - 13 - bottom);
        heading.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        heading.draw(batch, creating ? "New Game  /  Choose a slot" : "Load Game  /  Choose a saved run", left, top);
        font.draw(batch, "Up/Down select   |   Enter " + (creating ? "start" : "load") + "   |   Del delete   |   Esc back", left, top - 33);
        float rowY = top - 130;
        for (var slot : slots) {
            var background = skin.getDrawable(slot.number() == selected ? "hover" : "panel");
            background.draw(batch, left, rowY, panelWidth, 54);
            boolean enabled = creating || TitleMenu.canLoad(slot);
            if (!enabled) font.setColor(.65f,.63f,.60f,1f);
            String location = slot.room() == null ? slot.occupied() ? "Unavailable" : "Empty"
                : assets.rooms().containsKey(slot.room()) ? assets.rooms().get(slot.room()).title() : slot.room().value();
            font.draw(batch, "Slot " + slot.number() + "  -  " + location, left + 14, rowY + 45);
            if (slot.room() != null) {
                String time = slot.playTicks() < 0 ? "Unknown" : playtime(slot.playTicks());
                String saved = slot.savedAt() == null ? "Unknown" : DATE.format(slot.savedAt());
                font.draw(batch, "Playtime: " + time + "   |   Last saved: " + saved, left + 14, rowY + 22);
            } else {
                font.draw(batch, slot.occupied() ? slot.notice().title() : creating ? "Start a new run" : "No saved game",
                    left + 14, rowY + 22);
            }
            font.setColor(skin.getColor("ivory"));
            if (slot.occupied()) {
                float buttonX = left + panelWidth - 94;
                skin.getDrawable("panel").draw(batch, buttonX, rowY + 9, 85, 36);
                font.draw(batch, "Delete", buttonX, rowY + 34, 85, Align.center, false);
            }
            rowY -= 64;
        }
        var notice = override.title().isEmpty() && !slots.isEmpty() ? slots.get(selected - 1).notice() : override;
        if (!notice.title().isEmpty()) {
            font.setColor(1f, notice.blocksPlay() ? .68f : .89f, .52f, 1f);
            font.draw(batch, notice.title(), left, rowY + 45);
            font.setColor(skin.getColor("ivory"));
            font.draw(batch, notice.detail(), left, rowY + 22, panelWidth, Align.left, true);
        }
        heading.setColor(1,1,1,1);
        font.setColor(1,1,1,1);
    }

    static String playtime(long ticks) {
        long seconds = ticks / FixedStepClock.TICKS_PER_SECOND;
        return "%d:%02d:%02d".formatted(seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}

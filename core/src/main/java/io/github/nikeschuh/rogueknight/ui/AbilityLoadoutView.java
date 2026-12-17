package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.assets.AbilityIcons;
import io.github.nikeschuh.rogueknight.input.KeyBindings;

public final class AbilityLoadoutView {
    public static final int BACK = AbilityLoadout.SIZE;
    private static final int WIDTH = 448;
    private static final int HEIGHT = 342;
    private static final int START = 94;
    private static final int ROW = 43;
    private static final int BUTTON = 37;

    private AbilityLoadoutView() {}

    public static int rowAt(int width, int height, int mouseX, int mouseY) {
        int relativeX = mouseX - (width - WIDTH) / 2;
        int relativeY = mouseY - (height - HEIGHT) / 2 - START;
        if (relativeX < 22 || relativeX >= WIDTH - 22 || relativeY < 0
            || relativeY / ROW > BACK || relativeY % ROW >= BUTTON) return -1;
        return relativeY / ROW;
    }

    public static void menu(SpriteBatch batch, Skin skin, Texture pixel, int width, int height, AbilityLoadout value,
                            KeyBindings keys, AbilityIcons icons, int selected, String error) {
        batch.setColor(0, 0, 0, .54f);
        batch.draw(pixel, 0, 0, width, height);
        batch.setColor(1,1,1,1);
        int left = (width - WIDTH) / 2, top = (height + HEIGHT) / 2, x = left + 22;
        int content = WIDTH - 44;
        skin.getDrawable("menu-scrim").draw(batch, left, top - HEIGHT, WIDTH, HEIGHT);
        var title = skin.getFont("value");
        var font = skin.getFont("small");
        title.setColor(skin.getColor("ivory"));
        font.setColor(skin.getColor("ivory"));
        title.draw(batch, "Ability Loadout", x, top - 26);
        font.draw(batch, "Quick slot edits save to this run.", x, top - 58);
        for (int i = 0; i <= BACK; i++) {
            int y = top - START - i * ROW;
            skin.getDrawable(i == selected ? "hover" : "panel").draw(batch, x, y - BUTTON, content, BUTTON);
            if (i == BACK) font.draw(batch, "Back", x + 13, y - 10);
            else {
                String key = keys.label(AbilityLoadout.QUICK_KEYS.get(i));
                font.draw(batch, "Slot " + (i + 1) + "  [" + key + "]", x + 13, y - 10);
                icons.draw(batch, value.at(i), x + content - 34, y - 26);
                font.draw(batch, value.at(i).label(), x + 147, y - 10, content - 191, Align.right, false);
            }
        }
        font.draw(batch, error.isEmpty() ? "Left/Right or Enter changes a slot  |  Esc back" : error, x, top - 302, content,
            Align.left, true);
        font.setColor(1,1,1,1);
        title.setColor(1,1,1,1);
    }

    /** Native-resolution key and name reminders, right of the original action HUD. */
    public static void quickBar(SpriteBatch batch, Skin skin, int width, AbilityLoadout value, KeyBindings keys, AbilityIcons icons) {
        int tile = Math.min(130, (width - 250) / AbilityLoadout.SIZE);
        if (tile < 62) return;
        var font = skin.getFont("small");
        font.setColor(skin.getColor("ivory"));
        int x = width - 16 - tile * AbilityLoadout.SIZE;
        for (int i = 0; i < AbilityLoadout.SIZE; i++) {
            var slot = value.at(i);
            String key = keys.label(AbilityLoadout.QUICK_KEYS.get(i));
            skin.getDrawable("panel").draw(batch, x + tile * i, 16, tile - 4, 33);
            icons.draw(batch, slot, x + tile * i + 7, 24);
            String reminder = key + " · " + switch (slot) {
                case SWORD -> "Sword";
                case DODGE -> "Dodge";
                case FLASK -> "Flask";
                case LONG_BOW -> "Bow";
                case SACRED_BOLT -> "Bolt";
                case SPRING_SNARE -> "Snare";
                case EMPTY -> "Empty";
            };
            font.draw(batch, reminder, x + tile * i + 27, 39, 0, reminder.length(), tile - 35, Align.center,
                false, "...");
        }
        font.setColor(1,1,1,1);
    }
}

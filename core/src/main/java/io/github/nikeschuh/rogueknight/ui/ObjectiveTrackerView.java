package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.story.StoryObjectives;

public final class ObjectiveTrackerView {
    private ObjectiveTrackerView() {}

    static void draw(SpriteBatch batch, Skin skin, int x, int y, int width, StoryObjectives.View snapshot) {
        var text = skin.getFont("small");
        var heading = skin.getFont("value");
        var ivory = skin.getColor("ivory");
        heading.setColor(1f, .8f, .52f, 1f);
        heading.draw(batch, "Main route", x, y);
        heading.setColor(ivory);
        text.setColor(ivory);
        int start = y - 25;
        skin.getDrawable("hover").draw(batch, x, start - 68, width, 68);
        text.draw(batch, snapshot.main().title(), x + 12, start - 10);
        text.draw(batch, snapshot.main().direction(), x + 12, start - 33, width - 24, Align.left, true);

        int optional = start - 85;
        heading.setColor(.64f, .83f, .89f, 1f);
        heading.draw(batch, "Optional clues", x, optional);
        heading.setColor(ivory);
        int row = optional - 26;
        if (snapshot.optional().isEmpty()) text.draw(batch, "No open clue leads.", x + 12, row - 10);
        for (var lead : snapshot.optional()) {
            skin.getDrawable("panel").draw(batch, x, row - 58, width, 58);
            text.draw(batch, lead.title(), x + 12, row - 10);
            text.draw(batch, lead.direction(), x + 12, row - 33, width - 24, Align.left, true);
            row -= 65;
        }
    }

    public static void ribbon(SpriteBatch batch, Skin skin, int screenWidth, int screenHeight, StoryObjectives.Main main) {
        int width = Math.min(344, screenWidth - 360);
        if (width <= 0) return;
        int x = screenWidth - width - 18;
        int y = screenHeight - 97;
        skin.getDrawable("panel").draw(batch, x, y, width, 31);
        var text = skin.getFont("small");
        text.setColor(1f, .81f, .56f, 1f);
        var layout = new GlyphLayout();
        var caption = "Main: " + main.title();
        layout.setText(text, caption, 0, caption.length(), text.getColor(), width - 20, Align.left, false, "...");
        text.draw(batch, layout, x + width - 10 - layout.width, y + 22);
        text.setColor(1, 1, 1, 1);
    }
}

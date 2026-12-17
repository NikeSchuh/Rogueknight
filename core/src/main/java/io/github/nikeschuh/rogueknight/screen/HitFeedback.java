package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fixed-tick, bounded local hit effects. Numbers yield to warning cues and to other numbers. */
final class HitFeedback {
    private static final int NUMBER_TICKS = 30;
    private static final int FLASH_TICKS = 5;
    private static final int SPARK_TICKS = 14;
    private static final int MAX_TARGETS = 8;
    private final Map<Long, Mark> marks = new LinkedHashMap<>();
    private final GlyphLayout layout = new GlyphLayout();

    private record Mark(Point point, long tick, int amount) {}

    void add(long actorId, Point location, int amount, long tick) {
        if (amount <= 0) return;
        var old = marks.remove(actorId);
        if (old != null && tick - old.tick() <= 7) amount = (int) Math.min(Integer.MAX_VALUE, (long) amount + old.amount());
        marks.put(actorId, new Mark(location, tick, amount));
        if (marks.size() > MAX_TARGETS) marks.remove(marks.keySet().iterator().next());
    }

    void step(long now) { marks.values().removeIf(mark -> now - mark.tick() >= NUMBER_TICKS); }
    void clear() { marks.clear(); }

    boolean flashes(long id, long now) {
        var mark = marks.get(id);
        return mark != null && now - mark.tick() < FLASH_TICKS;
    }

    void drawEmissive(SpriteBatch batch, Texture pixel, long now, boolean reduced) {
        if (marks.isEmpty()) return;
        batch.begin();
        for (var mark : marks.values()) {
            int age = (int) (now - mark.tick());
            if (age < 0 || age >= SPARK_TICKS) continue;
            float x = Math.round(mark.point().x()), y = Math.round(mark.point().y());
            float alpha = (1 - age / (float) SPARK_TICKS) * (reduced ? .38f : .76f);
            batch.setColor(1, .61f, .27f, alpha);
            float reach = 10 + age / 3;
            batch.draw(pixel, x + reach, y + 4 + age / 3, 2, 1);
            batch.draw(pixel, x - reach - 1, y + 8 + age / 4, 2, 1);
            batch.draw(pixel, x + 5, y + 17 + age / 3, 1, 2);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    static Bounds place(double x, double y, double width, double height, List<Bounds> blocked, Bounds screen) {
        for (double offsetX : new double[]{18, -18 - width, 34, -34 - width}) {
            var label = new Bounds(Math.round(x + offsetX), Math.round(y), width, height);
            if (label.left() < screen.left() || label.bottom() < screen.bottom()
                || label.left() + width > screen.left() + screen.width()
                || label.bottom() + height > screen.bottom() + screen.height()) continue;
            if (blocked.stream().noneMatch(label::overlaps)) return label;
        }
        return null;
    }

    void draw(SpriteBatch batch, BitmapFont font, long tick, Bounds world, List<Bounds> cueBounds) {
        var blocked = new ArrayList<>(cueBounds);
        batch.begin();
        for (var mark : marks.values()) {
            double progress = (tick - mark.tick()) / (double) NUMBER_TICKS;
            float alpha = (float) Math.min(1, (1 - progress) * 2);
            String text = Integer.toString(mark.amount());
            layout.setText(font, text);
            var position = place(mark.point().x(), mark.point().y() + 14 + 12 * progress,
                Math.ceil(layout.width) + 2, Math.ceil(layout.height) + 3, blocked, world);
            if (position == null) continue;
            blocked.add(position);
            float x = (float) position.left();
            float y = (float) (position.bottom() + position.height() - 1);
            font.setColor(.07f, .05f, .04f, alpha);
            font.draw(batch, layoutWithColor(font, text), x + 1, y - 1);
            font.setColor(1f, .91f, .77f, alpha);
            font.draw(batch, layoutWithColor(font, text), x, y);
        }
        font.setColor(1, 1, 1, 1);
        batch.end();
    }

    private GlyphLayout layoutWithColor(BitmapFont font, String text) {
        layout.setText(font, text);
        return layout;
    }
}

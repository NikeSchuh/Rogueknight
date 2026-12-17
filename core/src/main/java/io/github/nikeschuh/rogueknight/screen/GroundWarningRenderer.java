package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;

import java.util.ArrayList;
import java.util.List;

/** One-pixel fill runs sampled from the authoritative strike shape at pixel centers. */
final class GroundWarningRenderer {
    private record Run(int x, int y, int width) {}
    private final List<Run> fill;
    private final float r;
    private final float g;
    private final float b;
    private final Point timerAnchor;

    GroundWarningRenderer(GroundFootprint footprint, Point timerAnchor) {
        this.timerAnchor = timerAnchor;
        var extent = footprint.extent();
        var rows = new ArrayList<Run>();
        int left = (int) Math.floor(extent.left());
        int right = (int) Math.ceil(extent.left() + extent.width());
        int bottom = (int) Math.floor(extent.bottom());
        int top = (int) Math.ceil(extent.bottom() + extent.height());
        for (int y = bottom; y < top; y++) {
            int runStart = left;
            boolean inside = false;
            for (int x = left; x <= right; x++) {
                boolean next = x < right && footprint.contains(x + .5, y + .5);
                if (inside && !next) rows.add(new Run(runStart, y, x - runStart));
                else if (!inside && next) runStart = x;
                inside = next;
            }
        }
        fill = List.copyOf(rows);
        if (footprint instanceof GroundFootprint.Lane) { r = .98f; g = .81f; b = .24f; }
        else if (footprint instanceof GroundFootprint.Circle) { r = .98f; g = .35f; b = .70f; }
        else { r = 1f; g = .42f; b = .22f; }
    }

    void drawFill(SpriteBatch batch, Texture pixel, int ticksRemaining, int startupTicks, boolean active, boolean reduced) {
        float remaining = remaining(ticksRemaining, startupTicks);
        batch.begin();
        batch.setColor(r, g, b, warningOpacity(remaining, active, reduced));
        for (var run : fill) batch.draw(pixel, run.x(), run.y(), run.width(), 1);
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    static float warningOpacity(float remaining, boolean active, boolean reduced) {
        if (reduced) return active ? .43f : .30f + .13f * (1f - remaining);
        return active ? .83f : .27f + .30f * (1f - remaining);
    }

    Bounds cueBounds() {
        return new Bounds(Math.round(timerAnchor.x()) - 17, Math.round(timerAnchor.y()) + 21, 34, 5);
    }

    void drawCue(SpriteBatch batch, Texture pixel, int ticksRemaining, int startupTicks) {
        if (ticksRemaining <= 0) return;
        var cue = cueBounds();
        float x = (float) cue.left(), y = (float) cue.bottom();
        batch.begin();
        batch.setColor(.10f, .08f, .08f, .92f);
        batch.draw(pixel, x, y, 34, 5);
        batch.setColor(1f, 1f, .86f, 1);
        batch.draw(pixel, x + 1, y + 1, Math.max(1, Math.round(32 * remaining(ticksRemaining, startupTicks))), 3);
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    private float remaining(int ticks, int duration) {
        return Math.max(0, Math.min(1, ticks / (float) duration));
    }
}

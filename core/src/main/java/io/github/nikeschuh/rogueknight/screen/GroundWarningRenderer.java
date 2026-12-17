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
    private final List<Run> outline;
    private final List<Run> keyline;
    private final float r;
    private final float g;
    private final float b;
    private final Point timerAnchor;

    GroundWarningRenderer(GroundFootprint footprint, Point timerAnchor) {
        this.timerAnchor = timerAnchor;
        var extent = footprint.extent();
        int left = (int) Math.floor(extent.left());
        int right = (int) Math.ceil(extent.left() + extent.width());
        int bottom = (int) Math.floor(extent.bottom());
        int top = (int) Math.ceil(extent.bottom() + extent.height());
        int width = right - left, height = top - bottom;
        var shape = new boolean[height + 2][width + 2];
        for (int y = 1; y <= height; y++) {
            for (int x = 1; x <= width; x++) shape[y][x] = footprint.contains(left + x - .5, bottom + y - .5);
        }
        fill = runs(shape, left, bottom, false);
        outline = runs(shape, left, bottom, true);
        // Dark one-pixel contrast rim outside the true footprint; never read as part of the strike.
        var outer = new boolean[height + 4][width + 4];
        for (int y = 0; y <= height + 1; y++) {
            for (int x = 0; x <= width + 1; x++) {
                outer[y + 1][x + 1] = !shape[y][x] && neighboring(shape, x, y);
            }
        }
        keyline = runs(outer, left - 1, bottom - 1, false);
        if (footprint instanceof GroundFootprint.Lane) { r = .98f; g = .81f; b = .24f; }
        else if (footprint instanceof GroundFootprint.Circle) { r = .98f; g = .35f; b = .70f; }
        else { r = 1f; g = .42f; b = .22f; }
    }

    private static boolean neighboring(boolean[][] shape, int x, int y) {
        return x > 0 && shape[y][x - 1] || x + 1 < shape[y].length && shape[y][x + 1]
            || y > 0 && shape[y - 1][x] || y + 1 < shape.length && shape[y + 1][x];
    }

    private static List<Run> runs(boolean[][] shape, int left, int bottom, boolean edgeOnly) {
        var rows = new ArrayList<Run>();
        for (int y = 1; y < shape.length - 1; y++) {
            int start = 1;
            boolean inside = false;
            for (int x = 1; x < shape[y].length; x++) {
                boolean next = shape[y][x] && (!edgeOnly
                    || !shape[y][x - 1] || !shape[y][x + 1] || !shape[y - 1][x] || !shape[y + 1][x]);
                if (inside && !next) rows.add(new Run(left + start - 1, bottom + y - 1, x - start));
                else if (!inside && next) start = x;
                inside = next;
            }
        }
        return List.copyOf(rows);
    }

    void drawFill(SpriteBatch batch, Texture pixel, int ticksRemaining, int startupTicks, boolean active, boolean reduced) {
        float remaining = remaining(ticksRemaining, startupTicks);
        batch.begin();
        batch.setColor(r, g, b, warningOpacity(remaining, active, reduced));
        drawRuns(batch, pixel, fill);
        batch.setColor(.10f, .07f, .07f, 1f);
        drawRuns(batch, pixel, keyline);
        batch.setColor(r, .35f + .65f * g, .23f + .77f * b, 1f);
        drawRuns(batch, pixel, outline);
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    void protectFog(SpriteBatch batch, Texture pixel) {
        batch.begin();
        batch.setColor(1, 1, 1, 1);
        drawRuns(batch, pixel, fill);
        drawRuns(batch, pixel, keyline);
        batch.end();
    }

    void protectOutline(SpriteBatch batch, Texture pixel) {
        batch.begin();
        batch.setColor(1, 1, 1, 1);
        drawRuns(batch, pixel, outline);
        drawRuns(batch, pixel, keyline);
        batch.end();
    }

    private static void drawRuns(SpriteBatch batch, Texture pixel, List<Run> runs) {
        for (var run : runs) batch.draw(pixel, run.x(), run.y(), run.width(), 1);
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

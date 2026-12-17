package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.assets.PixelEffects;
import io.github.nikeschuh.rogueknight.assets.PixelEffects.Kind;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;
import io.github.nikeschuh.rogueknight.world.RoomMap;

import java.util.ArrayDeque;

/** Small, fixed-tick decorative loops; no idle dust and no decorative collision. */
final class WorldDecorations {
    private static final int MAX_DUST = 8;
    private static final double MAX_LIGHT_DISTANCE = 300;
    private final ArrayDeque<Puff> dust = new ArrayDeque<>();
    private record Puff(float x, float y, long tick) {}

    void footfall(double x, double y, long tick) {
        if (dust.size() >= MAX_DUST) dust.removeFirst();
        dust.addLast(new Puff((float) x, (float) y, tick));
    }

    void clear() { dust.clear(); }

    void draw(SpriteBatch batch, PixelEffects effects, RoomMap room, long tick, double rowanX, double rowanY, boolean reduced) {
        dust.removeIf(puff -> ms(tick - puff.tick()) >= effects.durationMs(Kind.DUST));
        long clock = ms(tick);
        batch.begin();
        try {
            for (var source : room.lights()) {
                var light = source.light();
                if (Math.abs(light.x() - rowanX) > MAX_LIGHT_DISTANCE || Math.abs(light.y() - rowanY) > MAX_LIGHT_DISTANCE) continue;
                long phase = clock + Math.round(light.x() * 3);
                if (source.spellWisp()) {
                    if (!reduced) effects.draw(batch, Kind.COLD_SPARKS, light.x(), light.y(), phase, true);
                } else if (source.id().contains("brazier") || source.id().contains("sconce")) {
                    effects.draw(batch, Kind.TORCH, light.x(), light.y() + 2, reduced ? 0 : phase, true);
                    if (!reduced) effects.draw(batch, Kind.EMBERS, light.x(), light.y() + 10, phase, true);
                }
            }
            for (var puff : dust) effects.draw(batch, Kind.DUST, puff.x(), puff.y(), ms(tick - puff.tick()), false);
        } finally {
            batch.end();
        }
    }

    private static long ms(long ticks) {
        long rate = FixedStepClock.TICKS_PER_SECOND;
        return ticks / rate * 1000 + ticks % rate * 1000 / rate;
    }
}

package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.assets.PixelEffects;
import io.github.nikeschuh.rogueknight.assets.PixelEffects.Kind;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;
import io.github.nikeschuh.rogueknight.world.RoomMap;

/** Small, fixed-tick decorative loops; no idle dust and no decorative collision. */
final class WorldDecorations {
    static final int MAX_DUST = 8;
    static final int MAX_CASTS = 8;
    private static final double MAX_LIGHT_DISTANCE = 300;
    private final TransientEffectPool dust = new TransientEffectPool(MAX_DUST);
    private final TransientEffectPool casts = new TransientEffectPool(MAX_CASTS);

    void footfall(double x, double y, long tick) {
        dust.add(x, y, tick);
    }

    void castBurst(double x, double y, long tick) { casts.add(x, y, tick); }

    void clear() {
        dust.clear();
        casts.clear();
    }

    void expire(long tick, int dustMs, int castMs) {
        dust.expire(tick, ticks(dustMs));
        casts.expire(tick, ticks(castMs));
    }

    int dustCount() { return dust.size(); }
    int castCount() { return casts.size(); }

    void draw(SpriteBatch batch, PixelEffects effects, RoomMap room, long tick, double rowanX, double rowanY, boolean reduced) {
        expire(tick, effects.durationMs(Kind.DUST), effects.durationMs(Kind.COLD_SPARKS));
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
            drawBursts(batch, effects, Kind.DUST, dust, tick);
            if (!reduced) drawBursts(batch, effects, Kind.COLD_SPARKS, casts, tick);
        } finally {
            batch.end();
        }
    }

    private static void drawBursts(SpriteBatch batch, PixelEffects effects, Kind kind, TransientEffectPool lane, long tick) {
        for (int i = 0; i < lane.size(); i++) {
            var burst = lane.at(i);
            effects.draw(batch, kind, (float) burst.x, (float) burst.y, ms(tick - burst.tick), false);
        }
    }

    private static long ticks(int millis) {
        return (millis * (long) FixedStepClock.TICKS_PER_SECOND + 999) / 1000;
    }

    private static long ms(long ticks) {
        long rate = FixedStepClock.TICKS_PER_SECOND;
        return ticks / rate * 1000 + ticks % rate * 1000 / rate;
    }
}

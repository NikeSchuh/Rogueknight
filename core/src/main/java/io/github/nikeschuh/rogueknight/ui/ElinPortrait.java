package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Original 16x16 authored pixel pattern for Elin. */
final class ElinPortrait {
    private static final String[] PIXELS = {
        "................","......oo........",".....ooro.......","....orraro......",
        "...orrraaao.....","..orraffraao....","..orafKfKrao....","..orafpffrao....",
        "...oarfqfaro....","...orrffarro....","...orrpforro....","....ocppcco.....",
        "...occggccco....","..ocggwggccco...","..ocgggggccco...","...ooooooooo...."
    };
    private static final String SYMBOLS = "orafKpq cgw".replace(" ", "");
    private static final Color[] COLORS = {
        Color.valueOf("291923"), Color.valueOf("87382f"), Color.valueOf("c56a46"),
        Color.valueOf("f4c299"), Color.valueOf("345361"), Color.valueOf("d3806d"),
        Color.valueOf("9b4746"), Color.valueOf("37475a"), Color.valueOf("5a7185"), Color.valueOf("f3bb6a")
    };

    private ElinPortrait() {}

    static void draw(SpriteBatch batch, Texture pixel, int x, int y) {
        batch.setColor(.16f, .13f, .18f, 1f);
        batch.draw(pixel, x, y, 64, 64);
        for (int row = 0; row < PIXELS.length; row++) {
            for (int col = 0; col < PIXELS[row].length(); col++) {
                int color = SYMBOLS.indexOf(PIXELS[row].charAt(col));
                if (color < 0) continue;
                batch.setColor(COLORS[color]);
                batch.draw(pixel, x + col * 4, y + (15 - row) * 4, 4, 4);
            }
        }
        batch.setColor(1, 1, 1, 1);
    }
}

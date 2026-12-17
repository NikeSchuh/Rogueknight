package io.github.nikeschuh.rogueknight.display;

import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.Preferences;
import io.github.nikeschuh.rogueknight.display.DisplayOptions.Mode;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;

/** Enumerates real monitor modes and keeps the resolution policy out of screen rendering. */
public final class GdxDisplay implements DisplayOptions.Backend {
    private static final int[][] WINDOW_SIZES = {
        {640, 420}, {800, 450}, {960, 540}, {1024, 576}, {1280, 720},
        {1600, 900}, {1920, 1080}, {2560, 1440}, {3840, 2160}
    };
    private final Graphics graphics;

    public GdxDisplay(Graphics graphics) { this.graphics = graphics; }

    @Override public Mode current() {
        if (graphics.isFullscreen()) {
            var mode = graphics.getDisplayMode(graphics.getMonitor());
            return new Mode(true, mode.width, mode.height);
        }
        return new Mode(false, Math.max(1, graphics.getWidth()), Math.max(1, graphics.getHeight()));
    }

    @Override public List<Mode> modes(boolean fullscreen) {
        var monitor = graphics.getMonitor();
        var nativeMode = graphics.getDisplayMode(monitor);
        var options = new LinkedHashSet<Mode>();
        if (fullscreen && graphics.supportsDisplayModeChange()) {
            for (var mode : graphics.getDisplayModes(monitor)) {
                if (mode.width >= 640 && mode.height >= 420) options.add(new Mode(true, mode.width, mode.height));
            }
        } else if (!fullscreen) {
            for (var size : WINDOW_SIZES) {
                if (size[0] <= nativeMode.width && size[1] <= nativeMode.height) {
                    options.add(new Mode(false, size[0], size[1]));
                }
            }
        }
        var actual = current();
        if (actual.fullscreen() == fullscreen) options.add(actual);
        return options.stream().sorted(Comparator.comparingInt(Mode::width).thenComparingInt(Mode::height)).toList();
    }

    @Override public boolean apply(Mode target) {
        if (!target.fullscreen()) return graphics.setWindowedMode(target.width(), target.height());
        if (!graphics.supportsDisplayModeChange()) return false;
        var monitor = graphics.getMonitor();
        var nativeMode = graphics.getDisplayMode(monitor);
        return java.util.Arrays.stream(graphics.getDisplayModes(monitor))
            .filter(mode -> mode.width == target.width() && mode.height == target.height())
            .max(Comparator.<Graphics.DisplayMode>comparingInt(mode -> mode.bitsPerPixel == nativeMode.bitsPerPixel ? 1 : 0)
                .thenComparingInt(mode -> mode.refreshRate))
            .map(graphics::setFullscreenMode).orElse(false);
    }

    public void load(Preferences prefs) {
        var saved = new Mode(prefs.getBoolean("display-fullscreen", false),
            Math.max(1, prefs.getInteger("display-width", 960)), Math.max(1, prefs.getInteger("display-height", 540)));
        if (!saved.equals(current()) && modes(saved.fullscreen()).contains(saved)) apply(saved);
    }

    public static void save(Preferences prefs, Mode mode) {
        prefs.putBoolean("display-fullscreen", mode.fullscreen());
        prefs.putInteger("display-width", mode.width());
        prefs.putInteger("display-height", mode.height());
        prefs.flush();
    }
}

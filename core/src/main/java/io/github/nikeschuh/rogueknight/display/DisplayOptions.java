package io.github.nikeschuh.rogueknight.display;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** A display change is only persistent after the timed preview is explicitly accepted. */
public final class DisplayOptions {
    public static final int CONFIRM_SECONDS = 10;
    public record Mode(boolean fullscreen, int width, int height) {
        public Mode {
            if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid display size");
        }
        public String resolution() { return width + " x " + height; }
        public String label() { return fullscreen ? "Fullscreen" : "Windowed"; }
    }

    public interface Backend {
        Mode current();
        List<Mode> modes(boolean fullscreen);
        boolean apply(Mode mode);
    }

    private final Backend backend;
    private final LongSupplier time;
    private final Consumer<Mode> persist;
    private Mode draft;
    private Mode previous;
    private long deadline;
    private String notice = "";

    public DisplayOptions(Backend backend, LongSupplier time, Consumer<Mode> persist) {
        this.backend = Objects.requireNonNull(backend);
        this.time = Objects.requireNonNull(time);
        this.persist = Objects.requireNonNull(persist);
        draft = backend.current();
    }

    public void begin() { draft = backend.current(); notice = ""; }
    public Mode draft() { return draft; }
    public Mode current() { return backend.current(); }
    public boolean pending() { return previous != null; }
    public String notice() { return notice; }

    public void toggleFullscreen() {
        var modes = backend.modes(!draft.fullscreen());
        if (modes.isEmpty()) {
            notice = "This display does not offer fullscreen switching.";
            return;
        }
        draft = modes.stream().min(java.util.Comparator.comparingLong(mode ->
            Math.abs((long) mode.width() - draft.width()) + Math.abs((long) mode.height() - draft.height()))).orElseThrow();
        notice = "";
    }

    public void cycleResolution(int direction) {
        var modes = backend.modes(draft.fullscreen());
        if (modes.isEmpty()) return;
        int index = modes.indexOf(draft);
        draft = modes.get(index < 0 ? 0 : Math.floorMod(index + direction, modes.size()));
        notice = "";
    }

    public boolean preview() {
        if (pending()) return false;
        var current = backend.current();
        if (current.equals(draft)) {
            notice = "This display mode is already active.";
            return false;
        }
        if (!backend.apply(draft)) {
            if (!backend.current().equals(current)) restore(current);
            draft = backend.current();
            notice = "Could not apply that display mode.";
            return false;
        }
        previous = current;
        deadline = time.getAsLong() + CONFIRM_SECONDS * 1_000_000_000L;
        notice = "";
        return true;
    }

    public int secondsLeft() {
        return pending() ? (int) Math.ceil(Math.max(0, deadline - time.getAsLong()) / 1_000_000_000d) : 0;
    }

    public boolean tick() {
        if (!pending() || deadline - time.getAsLong() > 0) return false;
        revert();
        return true;
    }

    public boolean confirm() {
        if (!pending() || tick()) return false;
        persist.accept(backend.current());
        previous = null;
        draft = backend.current();
        notice = "Display settings saved.";
        return true;
    }

    public void revert() {
        if (!pending()) return;
        var target = previous;
        previous = null;
        boolean restored = restore(target);
        draft = backend.current();
        notice = restored ? "Previous display mode restored." : "Previous mode unavailable; tried a windowed fallback.";
    }

    private boolean restore(Mode target) {
        if (backend.apply(target)) return true;
        var windows = backend.modes(false);
        var fallback = windows.stream().filter(mode -> mode.width() == 960 && mode.height() == 540)
            .findFirst().orElse(windows.isEmpty() ? new Mode(false, 960, 540) : windows.get(0));
        backend.apply(fallback);
        return false;
    }
}

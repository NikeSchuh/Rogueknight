package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Screen;

import java.util.Objects;
import java.util.function.Function;

/** Owns the active screen and disposes it when the application leaves its route. */
public final class ScreenRouter implements AutoCloseable {
    public enum Route { BOOT, TITLE, PLAY }

    private final Function<Route, Screen> factory;
    private Screen current;
    private Route route;
    private int width;
    private int height;

    public ScreenRouter(Function<Route, Screen> factory) {
        this.factory = Objects.requireNonNull(factory);
    }

    public void goTo(Route next) {
        Objects.requireNonNull(next);
        if (route == next) return;

        close();
        current = Objects.requireNonNull(factory.apply(next));
        route = next;
        try {
            current.show();
            if (width > 0 && height > 0) current.resize(width, height);
        } catch (RuntimeException | Error failure) {
            try {
                close();
            } catch (RuntimeException | Error cleanupFailure) {
                if (cleanupFailure != failure) failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    public void render(float delta) {
        if (current != null) current.render(delta);
    }

    public void resize(int width, int height) {
        this.width = width;
        this.height = height;
        if (current != null && width > 0 && height > 0) current.resize(width, height);
    }

    public void pause() {
        if (current != null) current.pause();
    }

    public void resume() {
        if (current != null) current.resume();
    }

    public Route route() {
        return route;
    }

    @Override
    public void close() {
        var outgoing = current;
        current = null;
        route = null;
        if (outgoing != null) {
            try {
                outgoing.hide();
            } finally {
                outgoing.dispose();
            }
        }
    }
}

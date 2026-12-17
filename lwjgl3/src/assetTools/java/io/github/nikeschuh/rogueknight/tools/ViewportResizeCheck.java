package io.github.nikeschuh.rogueknight.tools;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import io.github.nikeschuh.rogueknight.screen.WorldViewport;

/** Checks projection across a real desktop resize, using the same viewport as Play. */
public final class ViewportResizeCheck extends ApplicationAdapter {
    private final WorldViewport view = new WorldViewport();
    private boolean requested;

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Viewport Verification");
        config.setWindowedMode(1280, 720);
        config.disableAudio(true);
        config.setHdpiMode(HdpiMode.Pixels);
        new Lwjgl3Application(new ViewportResizeCheck(), config);
    }

    @Override
    public void resize(int width, int height) {
        view.resize(width, height, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
    }

    @Override
    public void render() {
        view.follow(24.6, -7.2);
        if (!requested) {
            require(view.unproject(768, 296).orElseThrow().equals(new WorldViewport.Point(89, 25)));
            requested = true;
            if (!Gdx.graphics.setWindowedMode(1000, 700)) throw new AssertionError("Desktop resize failed");
            return;
        }

        if (Gdx.graphics.getWidth() != 1000 || Gdx.graphics.getHeight() != 700) return;
        require(view.bounds().equals(new WorldViewport.Bounds(180, 170, 640, 360)));
        require(view.unproject(564, 318).orElseThrow().equals(new WorldViewport.Point(89, 25)));
        require(view.unproject(179, 350).isEmpty() && view.unproject(500, 169).isEmpty());
        Gdx.app.log("Viewport", "Mouse world projection matched before and after the 1280x720 to 1000x700 resize; bars ignored.");
        Gdx.app.exit();
    }

    private static void require(boolean valid) {
        if (!valid) throw new AssertionError("Viewport resize or mouse projection mismatch");
    }
}

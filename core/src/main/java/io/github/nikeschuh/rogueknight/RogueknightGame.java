package io.github.nikeschuh.rogueknight;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.screen.ScaffoldScreen;
import io.github.nikeschuh.rogueknight.screen.PlayDebugView;

import java.util.function.LongSupplier;
import java.util.function.Supplier;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;

public final class RogueknightGame extends ApplicationAdapter {
    private final boolean smokeTest;
    private final ScreenRouter screens;
    private final boolean simulateMissing;
    private final ActionInput input = new ActionInput();
    private GameAssets assets;
    private boolean playPaused;
    private boolean bootReady;
    private int smokePasses;

    public RogueknightGame(boolean smokeTest, boolean simulateMissing, LongSupplier seeds, Supplier<PlayDebugView> debugFactory) {
        this.smokeTest = smokeTest;
        this.simulateMissing = simulateMissing;
        screens = new ScreenRouter(route -> new ScaffoldScreen(route, smokeTest, assets, input, () -> playPaused,
            route == Route.PLAY ? seeds.getAsLong() : 0L, route == Route.PLAY ? debugFactory.get() : null));
    }

    @Override
    public void create() {
        Gdx.input.setInputProcessor(input);
        var content = ContentLoader.loadBundled();
        Gdx.app.log("Content", "Loaded " + content.enemies().size() + " enemies and "
            + content.encounters().size() + " encounters.");
        assets = new GameAssets(simulateMissing);
        screens.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        screens.goTo(Route.BOOT);
    }

    @Override
    public void resize(int width, int height) {
        screens.resize(width, height);
    }

    @Override
    public void render() {
        screens.render(Gdx.graphics.getDeltaTime());
        if (screens.route() == Route.BOOT) {
            // Draw the completed progress/report before changing screens.
            if (bootReady) screens.goTo(Route.TITLE);
            else bootReady = assets.update();
            input.clearPresses();
            return;
        }
        if (smokeTest) {
            advanceSmokeTest();
            return;
        }

        switch (screens.route()) {
            case BOOT -> throw new IllegalStateException("Boot is handled by the loader");
            case TITLE -> {
                if (input.takePress(Action.CONFIRM) && assets.room() != null) {
                    input.clear();
                    playPaused = false;
                    screens.goTo(Route.PLAY);
                } else if (input.takePress(Action.PAUSE)) Gdx.app.exit();
            }
            case PLAY -> {
                if (input.takePress(Action.PAUSE)) {
                    playPaused = !playPaused;
                    input.clear();
                }
                else if (playPaused && input.takePress(Action.CONFIRM)) {
                    input.clear();
                    screens.goTo(Route.TITLE);
                }
            }
        }
        input.clearPresses();
    }

    private void advanceSmokeTest() {
        switch (screens.route()) {
            case BOOT -> throw new IllegalStateException("Boot is handled by the loader");
            case TITLE -> {
                if (assets.room() == null) throw new IllegalStateException(assets.roomReport());
                screens.goTo(Route.PLAY);
            }
            case PLAY -> {
                if (++smokePasses == 2) {
                    Gdx.app.log("Rogueknight", "Desktop smoke test rendered boot, title and play twice.");
                    Gdx.app.exit();
                } else {
                    bootReady = false;
                    screens.goTo(Route.BOOT);
                }
            }
        }
    }

    public void windowFocused(boolean focused) {
        input.windowFocused(focused);
        if (!focused && !smokeTest && screens.route() == Route.PLAY) playPaused = true;
    }

    @Override
    public void pause() {
        input.lifecycleRunning(false);
        if (!smokeTest && screens.route() == Route.PLAY) playPaused = true;
        screens.pause();
    }

    @Override
    public void resume() {
        input.lifecycleRunning(true);
        screens.resume();
    }

    @Override
    public void dispose() {
        input.clear();
        if (Gdx.input.getInputProcessor() == input) Gdx.input.setInputProcessor(null);
        try {
            screens.close();
        } finally {
            if (assets != null) assets.dispose();
        }
    }
}

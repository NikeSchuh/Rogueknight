package io.github.nikeschuh.rogueknight;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import io.github.nikeschuh.rogueknight.screen.ScaffoldScreen;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;

public final class RogueknightGame extends ApplicationAdapter {
    private final boolean smokeTest;
    private final ScreenRouter screens;
    private int smokePasses;

    public RogueknightGame(boolean smokeTest) {
        this.smokeTest = smokeTest;
        screens = new ScreenRouter(route -> new ScaffoldScreen(route, smokeTest));
    }

    @Override
    public void create() {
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
        if (smokeTest) {
            advanceSmokeTest();
            return;
        }

        switch (screens.route()) {
            case BOOT -> screens.goTo(Route.TITLE);
            case TITLE -> {
                if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) screens.goTo(Route.PLAY);
                else if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) Gdx.app.exit();
            }
            case PLAY -> {
                if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) screens.goTo(Route.TITLE);
            }
        }
    }

    private void advanceSmokeTest() {
        switch (screens.route()) {
            case BOOT -> screens.goTo(Route.TITLE);
            case TITLE -> screens.goTo(Route.PLAY);
            case PLAY -> {
                if (++smokePasses == 2) {
                    Gdx.app.log("Rogueknight", "Desktop smoke test rendered boot, title and play twice.");
                    Gdx.app.exit();
                } else {
                    screens.goTo(Route.BOOT);
                }
            }
        }
    }

    @Override
    public void pause() {
        screens.pause();
    }

    @Override
    public void resume() {
        screens.resume();
    }

    @Override
    public void dispose() {
        screens.close();
    }
}

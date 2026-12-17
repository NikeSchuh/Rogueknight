package io.github.nikeschuh.rogueknight;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;

public final class RogueknightGame extends ApplicationAdapter {
    private final boolean smokeTest;
    private SpriteBatch batch;
    private BitmapFont font;

    public RogueknightGame(boolean smokeTest) {
        this.smokeTest = smokeTest;
    }

    @Override
    public void create() {
        batch = new SpriteBatch();
        font = new BitmapFont();
    }

    @Override
    public void resize(int width, int height) {
        batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
    }

    @Override
    public void render() {
        ScreenUtils.clear(0.10f, 0.075f, 0.065f, 1f);
        batch.begin();
        font.draw(batch, "Rogueknight", 28, Gdx.graphics.getHeight() - 28);
        font.draw(batch, "Desktop scaffold   |   Esc to exit", 28, Gdx.graphics.getHeight() - 55);
        batch.end();

        if (smokeTest) {
            Gdx.app.log("Rogueknight", "Desktop smoke test rendered a frame.");
        }
        if (smokeTest || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.app.exit();
        }
    }

    @Override
    public void dispose() {
        font.dispose();
        batch.dispose();
    }
}

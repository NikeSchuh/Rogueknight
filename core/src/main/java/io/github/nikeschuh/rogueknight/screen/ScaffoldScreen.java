package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;

/** Temporary screen content; every visit owns its own graphics resources. */
public final class ScaffoldScreen extends ScreenAdapter {
    private final Route route;
    private final boolean logLifecycle;
    private final GameAssets assets;
    private final PlaySimulation play;
    private final WorldViewport worldView = new WorldViewport();
    private long lastFrameNanos;
    private boolean loggedPreview;
    private SpriteBatch batch;
    private BitmapFont font;

    public ScaffoldScreen(Route route, boolean logLifecycle, GameAssets assets) {
        this.route = route;
        this.logLifecycle = logLifecycle;
        this.assets = assets;
        play = route == Route.PLAY ? new PlaySimulation() : null;
    }

    @Override
    public void show() {
        batch = new SpriteBatch();
        font = new BitmapFont();
        lastFrameNanos = System.nanoTime();
    }

    @Override
    public void resize(int width, int height) {
        worldView.resize(width, height);
    }

    @Override
    public void resume() {
        lastFrameNanos = System.nanoTime();
    }

    @Override
    public void render(float delta) {
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        if (width <= 0 || height <= 0) return;
        HdpiUtils.glViewport(0, 0, width, height);
        if (play != null) {
            advancePlay();
            ScreenUtils.clear(0, 0, 0, 1);
            drawWorld();
        } else {
            ScreenUtils.clear(0.10f, 0.075f, 0.065f, 1f);
        }
        batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
        var title = switch (route) {
            case BOOT -> "Rogueknight is starting";
            case TITLE -> "Rogueknight";
            case PLAY -> "Rogueknight | Play";
        };
        var hint = switch (route) {
            case BOOT -> "Loading assets: " + assets.percentLoaded() + "%";
            case TITLE -> "Enter to play   |   Esc to exit";
            case PLAY -> "Move: WASD or arrows   |   Esc to title";
        };
        batch.begin();
        font.draw(batch, title, 28, height - 28);
        font.draw(batch, hint, 28, height - 55);
        var report = assets.failureReport();
        if (report != null) font.draw(batch, report, 28, height - 79);
        if (route != Route.BOOT) {
            batch.draw(assets.preview(), 28, height - 160, 64, 64);
            font.draw(batch, assets.previewLabel(), 104, height - 110);
        }
        if (play != null) {
            var mouse = worldView.unproject(Gdx.input.getX(), Gdx.input.getY());
            String coordinates = mouse.map(p -> "Mouse world: " + Math.round(p.x()) + ", " + Math.round(p.y()))
                .orElse("Mouse outside world");
            font.draw(batch, coordinates, 28, height - 177);
        }
        batch.end();
        if (logLifecycle && route == Route.TITLE && !loggedPreview) {
            loggedPreview = true;
            Gdx.app.log("Assets", "Rendered " + assets.previewLabel());
        }
    }

    private void advancePlay() {
        long now = System.nanoTime();
        long elapsed = now - lastFrameNanos;
        lastFrameNanos = now;
        int x = axis(Input.Keys.D, Input.Keys.RIGHT) - axis(Input.Keys.A, Input.Keys.LEFT);
        int y = axis(Input.Keys.W, Input.Keys.UP) - axis(Input.Keys.S, Input.Keys.DOWN);
        play.advance(elapsed, x, y);
    }

    private int axis(int letter, int arrow) {
        return Gdx.input.isKeyPressed(letter) || Gdx.input.isKeyPressed(arrow) ? 1 : 0;
    }

    private void drawWorld() {
        var bounds = worldView.bounds();
        if (bounds.width() == 0) return;

        worldView.follow(play.drawX(), play.drawY());
        HdpiUtils.glViewport(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        HdpiUtils.glScissor(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        try {
            ScreenUtils.clear(0.12f, 0.105f, 0.085f, 1f);
            batch.getProjectionMatrix().setToOrtho2D((float) worldView.left(), (float) worldView.bottom(),
                WorldViewport.WIDTH, WorldViewport.HEIGHT);
            var tile = assets.preview();
            batch.begin();
            // A sparse reference grid makes camera motion visible before the room art arrives.
            int firstX = (int) Math.floor(worldView.left() / 64) * 64;
            int firstY = (int) Math.floor(worldView.bottom() / 64) * 64;
            batch.setColor(0.45f, 0.45f, 0.45f, 1f);
            for (int x = firstX; x <= firstX + WorldViewport.WIDTH + 64; x += 64) {
                for (int y = firstY; y <= firstY + WorldViewport.HEIGHT + 64; y += 64) {
                    batch.draw(tile, x, y, 16, 16);
                }
            }
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(tile, Math.round(play.drawX()) - 8, Math.round(play.drawY()) - 8, 16, 16);
            batch.end();
        } finally {
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
            HdpiUtils.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
    }

    @Override
    public void dispose() {
        try {
            if (font != null) font.dispose();
        } finally {
            font = null;
            if (batch != null) batch.dispose();
            batch = null;
        }
        if (logLifecycle) Gdx.app.log("Rogueknight", "Disposed " + route + " screen resources.");
    }
}

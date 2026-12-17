package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;

/** Temporary screen content; every visit owns its own graphics resources. */
public final class ScaffoldScreen extends ScreenAdapter {
    private final Route route;
    private final boolean logLifecycle;
    private final GameAssets assets;
    private boolean loggedPreview;
    private SpriteBatch batch;
    private BitmapFont font;

    public ScaffoldScreen(Route route, boolean logLifecycle, GameAssets assets) {
        this.route = route;
        this.logLifecycle = logLifecycle;
        this.assets = assets;
    }

    @Override
    public void show() {
        batch = new SpriteBatch();
        font = new BitmapFont();
    }

    @Override
    public void resize(int width, int height) {
        batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
    }

    @Override
    public void render(float delta) {
        ScreenUtils.clear(0.10f, 0.075f, 0.065f, 1f);
        var title = switch (route) {
            case BOOT -> "Rogueknight is starting";
            case TITLE -> "Rogueknight";
            case PLAY -> "Rogueknight | Play";
        };
        var hint = switch (route) {
            case BOOT -> "Loading assets: " + assets.percentLoaded() + "%";
            case TITLE -> "Enter to play   |   Esc to exit";
            case PLAY -> "Play scaffold   |   Esc to title";
        };
        int height = Gdx.graphics.getHeight();
        batch.begin();
        font.draw(batch, title, 28, height - 28);
        font.draw(batch, hint, 28, height - 55);
        var report = assets.failureReport();
        if (report != null) font.draw(batch, report, 28, height - 79);
        if (route != Route.BOOT) {
            batch.draw(assets.preview(), 28, height - 160, 64, 64);
            font.draw(batch, assets.previewLabel(), 104, height - 110);
        }
        batch.end();
        if (logLifecycle && route == Route.TITLE && !loggedPreview) {
            loggedPreview = true;
            Gdx.app.log("Assets", "Rendered " + assets.previewLabel());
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

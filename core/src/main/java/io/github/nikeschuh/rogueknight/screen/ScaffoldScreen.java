package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;

import java.util.function.BooleanSupplier;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.FootCollision;

/** Temporary screen content; every visit owns its own graphics resources. */
public final class ScaffoldScreen extends ScreenAdapter {
    private final Route route;
    private final boolean logLifecycle;
    private final GameAssets assets;
    private final PlaySimulation play;
    private final WorldViewport worldView = new WorldViewport();
    private final ActionInput input;
    private final BooleanSupplier paused;
    private long lastFrameNanos;
    private String lastAction = "";
    private OrthogonalTiledMapRenderer mapRenderer;
    private RoomDepthRenderer depthRenderer;
    private TextureRegion rowan;
    private boolean loggedPreview;
    private SpriteBatch batch;
    private BitmapFont font;

    public ScaffoldScreen(Route route, boolean logLifecycle, GameAssets assets, ActionInput input, BooleanSupplier paused) {
        this.route = route;
        this.logLifecycle = logLifecycle;
        this.assets = assets;
        this.input = input;
        this.paused = paused;
        play = route == Route.PLAY ? startRoom(assets.room()) : null;
    }

    @Override
    public void show() {
        batch = new SpriteBatch();
        font = new BitmapFont();
        if (play != null) {
            mapRenderer = new OrthogonalTiledMapRenderer(assets.room().map(), 1f, batch);
            depthRenderer = new RoomDepthRenderer(assets.room().map());
            rowan = new TextureRegion(assets.preview());
            if (logLifecycle) {
                verifyDoorway(assets.room());
                verifyCollisions(assets.room());
                depthRenderer.verifyArch();
                Gdx.app.log("Room", "Verified Ashwick arch order and fade on the north and south sides.");
            }
        }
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
            drawWorld(delta);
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
            case TITLE -> assets.room() == null ? "Room unavailable   |   Esc to exit" : "Enter to play   |   Esc to exit";
            case PLAY -> paused.getAsBoolean() ? "Paused   |   Esc to resume   |   Enter for title"
                : "Move: WASD/arrows   |   E interact   |   LMB/J attack   |   Space dodge   |   Esc pause";
        };
        batch.begin();
        font.draw(batch, title, 28, height - 28);
        font.draw(batch, hint, 28, height - 55);
        var report = assets.failureReport();
        if (report != null) font.draw(batch, report, 28, height - 79);
        if (assets.roomReport() != null) font.draw(batch, assets.roomReport(), 28, height - 174);
        if (route != Route.BOOT) {
            batch.draw(assets.preview(), 28, height - 160, 64, 64);
            font.draw(batch, assets.previewLabel(), 104, height - 110);
        }
        if (play != null) {
            var mouse = input.aim().flatMap(aim -> worldView.unproject(aim.screenX(), aim.screenY()));
            String coordinates = mouse.map(p -> "Mouse world: " + Math.round(p.x()) + ", " + Math.round(p.y()))
                .orElse("Mouse outside world");
            font.draw(batch, coordinates, 28, height - 177);
            if (!lastAction.isEmpty()) font.draw(batch, "Input: " + lastAction, 28, height - 199);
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
        if (paused.getAsBoolean() || !input.active()) return;
        play.advance(elapsed, input.walkX(), input.walkY());
        if (input.takePress(Action.INTERACT)) lastAction = "Interact";
        if (input.takePress(Action.ATTACK)) lastAction = "Attack";
        if (input.takePress(Action.DODGE)) lastAction = "Dodge";
    }

    private void drawWorld(float delta) {
        var bounds = worldView.bounds();
        if (bounds.width() == 0) return;

        var room = assets.room();
        double actorX = play.drawX();
        double actorY = play.drawY();
        worldView.follow(actorX, actorY);
        HdpiUtils.glViewport(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        HdpiUtils.glScissor(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        try {
            ScreenUtils.clear(0.12f, 0.105f, 0.085f, 1f);
            batch.getProjectionMatrix().setToOrtho2D((float) worldView.left(), (float) worldView.bottom(),
                WorldViewport.WIDTH, WorldViewport.HEIGHT);
            mapRenderer.setView(batch.getProjectionMatrix(), (float) worldView.left(), (float) worldView.bottom(),
                WorldViewport.WIDTH, WorldViewport.HEIGHT);
            mapRenderer.render(room.underActors());
            depthRenderer.draw(batch, rowan, actorX, actorY, delta);
        } finally {
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
            HdpiUtils.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
    }

    private PlaySimulation startRoom(RoomMap room) {
        var spawn = room.player();
        return new PlaySimulation(FootCollision.forRoom(room), spawn.x(), spawn.y());
    }

    private void verifyCollisions(RoomMap room) {
        var collision = FootCollision.forRoom(room);
        // West face of the northwest pillar in the authored Ashwick room.
        var pillar = new PlaySimulation(collision, 104, 216);
        pillar.step(1, 1);
        if (pillar.x() != 104 || pillar.y() <= 216) {
            throw new IllegalStateException("Player did not slide along the Ashwick pillar");
        }
        for (int i = 0; i < 24; i++) pillar.step(1, 1);
        if (pillar.x() <= 104) throw new IllegalStateException("Player did not clear the pillar corner");

        var outside = room.spawns().get("entry-outside");
        var edge = new PlaySimulation(collision, outside.x(), outside.y());
        for (int i = 0; i < 60; i++) edge.step(0, -1);
        if (edge.y() != FootCollision.HEIGHT / 2.0) {
            throw new IllegalStateException("Player crossed the Ashwick map edge");
        }
        Gdx.app.log("Room", "Verified foot-box sliding at the Ashwick pillar and blocking at the map edge.");
    }

    private void verifyDoorway(RoomMap room) {
        var inside = room.player();
        var outside = room.spawns().get("entry-outside");
        if (outside == null || !room.hasClearPassage(inside, outside, RoomMap.PLAYER_SIZE)) {
            throw new IllegalStateException("Ashwick doorway does not fit Rowan's footprint");
        }
        var besideLeaf = new RoomMap.Spawn(outside.x() + 24, outside.y());
        var insideBesideLeaf = new RoomMap.Spawn(inside.x() + 24, inside.y());
        if (room.hasClearPassage(insideBesideLeaf, besideLeaf, RoomMap.PLAYER_SIZE)) {
            throw new IllegalStateException("Doorway check should detect the open leaf's collision footprint");
        }
        Gdx.app.log("Room", "Verified 16px player passage through the Tiled doorway; the open door leaf blocks the offset route.");
    }

    @Override
    public void dispose() {
        try {
            if (mapRenderer != null) mapRenderer.dispose();
            if (font != null) font.dispose();
        } finally {
            font = null;
            if (batch != null) batch.dispose();
            batch = null;
        }
        if (logLifecycle) Gdx.app.log("Rogueknight", "Disposed " + route + " screen resources.");
    }
}

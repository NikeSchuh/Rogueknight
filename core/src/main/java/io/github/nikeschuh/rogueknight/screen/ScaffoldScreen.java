package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;

import java.util.function.BooleanSupplier;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.animation.ActorLocomotion;
import io.github.nikeschuh.rogueknight.animation.SwordSwing;
import io.github.nikeschuh.rogueknight.simulation.WalkDirection;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

/** Temporary screen content; every visit owns its own graphics resources. */
public final class ScaffoldScreen extends ScreenAdapter {
    private final Route route;
    private final boolean logLifecycle;
    private final GameAssets assets;
    private PlaySimulation play;
    private final long runSeed;
    private final PlayDebugView debug;
    private boolean debugVisible;
    private long completedRoomTicks;
    private long lastTickNanos;
    private RoomTravel travel;
    private RoomTravel.Arrival pendingArrival;
    private final WorldViewport worldView = new WorldViewport();
    private final ActionInput input;
    private final BooleanSupplier paused;
    private long lastFrameNanos;
    private String lastAction = "";
    private OrthogonalTiledMapRenderer mapRenderer;
    private RoomDepthRenderer depthRenderer;
    private ActorLocomotion rowan;
    private SwordSwing swordSwing;
    private Texture highlightPixel;
    private InteractionTargeting.Target selectedTarget;
    private ActionInput.Aim lastAim;
    private boolean mouseFacing;
    private double facingX;
    private double facingY = -1;
    private boolean loggedPreview;
    private SpriteBatch batch;
    private BitmapFont font;

    public ScaffoldScreen(Route route, boolean logLifecycle, GameAssets assets, ActionInput input, BooleanSupplier paused, long runSeed, PlayDebugView debug) {
        this.route = route;
        this.logLifecycle = logLifecycle;
        this.assets = assets;
        this.input = input;
        this.paused = paused;
        this.runSeed = runSeed;
        this.debug = debug;

    }

    @Override
    public void show() {
        batch = new SpriteBatch();
        font = new BitmapFont();
        if (route == Route.PLAY) {
            travel = new RoomTravel(assets.rooms(), RoomTravel.ENTRY);
            rowan = assets.rowan().newLocomotion();
            swordSwing = assets.rowan().newSwing();
            loadRoom(travel.room().player());
            highlightPixel = makeHighlightPixel();
            if (logLifecycle) {
                verifyDoorway(assets.room());
                verifyCollisions(assets.room());
                depthRenderer.verifyArch(assets.rowan().sprite(rowan.pose()));
                verifyInteractionTurn(assets.room());
                verifyRoomTravel();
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
            debugVisible = debug != null && debug.frame(input.active());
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
            case PLAY -> "Rogueknight | " + travel.room().title();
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
            if (selectedTarget != null) font.draw(batch, "[E] " + selectedTarget.prompt(), 0, 29, width, Align.center, false);
            if (debugVisible) debug.hud(batch, font, height, travel.currentRoom().toString(), runSeed,
                completedRoomTicks + play.ticks(), lastTickNanos);
        }
        batch.end();
        if (pendingArrival != null) {
            loadRoom(pendingArrival.spawn());
            pendingArrival = null;
        }
        if (logLifecycle && route == Route.TITLE && !loggedPreview) {
            loggedPreview = true;
            Gdx.app.log("Assets", "Rendered " + assets.previewLabel());
        }
    }

    private void advancePlay() {
        long now = System.nanoTime();
        long elapsed = now - lastFrameNanos;
        lastFrameNanos = now;
        if (paused.getAsBoolean() || !input.active()) {
            swordSwing.clearQueued();
            return;
        }
        // The app clears input edges after each draw; hold the request until the next fixed tick.
        if (input.takePress(Action.ATTACK) && swordSwing.queue()) lastAction = "Sword wind-up";
        if (debugVisible) play.advanceMeasured(elapsed, input.walkX(), input.walkY(), nanos -> lastTickNanos = nanos);
        else play.advance(elapsed, input.walkX(), input.walkY());

        if (input.takePress(Action.DODGE)) lastAction = "Dodge";
    }

    private void stepRowan(WalkDirection direction, boolean moved) {
        rowan.step(direction, moved);
        swordSwing.step(rowan.pose().facing()).ifPresent(contact -> lastAction = "Blade contact");
    }

    private void drawWorld(float delta) {
        var bounds = worldView.bounds();
        if (bounds.width() == 0) return;

        var room = travel.room();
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
            depthRenderer.draw(batch, assets.rowan().sprite(rowan.pose(), swordSwing), actorX, actorY, delta);
            updateInteraction(play.x(), play.y());
            if (selectedTarget != null) drawHighlight(selectedTarget.bounds());
            if (debugVisible) debug.world(batch.getProjectionMatrix(), room, depthRenderer.pivots(), actorX, actorY);
        } finally {
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
            HdpiUtils.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
    }

    private void updateInteraction(double x, double y) {
        selectedTarget = null;
        if (paused.getAsBoolean() || !input.active()) return;

        var aim = input.aim().orElse(null);
        int walkX = input.walkX();
        int walkY = input.walkY();
        if (aim != null && !aim.equals(lastAim)) mouseFacing = true;
        else if (walkX != 0 || walkY != 0) mouseFacing = false;
        lastAim = aim;
        var point = aim == null || !mouseFacing ? null : worldView.unproject(aim.screenX(), aim.screenY()).orElse(null);
        if (point != null && (point.x() != x || point.y() != y)) {
            facingX = point.x() - x;
            facingY = point.y() - y;
        } else if (walkX != 0 || walkY != 0) {
            facingX = walkX;
            facingY = walkY;
        }
        travel.updatePosition(x, y);
        selectedTarget = InteractionTargeting.select(travel.room().interactables().stream()
            .filter(target -> !travel.locked(target.id())).toList(), x, y, facingX, facingY).orElse(null);
        if (input.takePress(Action.INTERACT) && selectedTarget != null) {
            pendingArrival = travel.enter(selectedTarget.id()).orElse(null);
            if (pendingArrival == null) lastAction = selectedTarget.prompt();
        }
    }

    private Texture makeHighlightPixel() {
        var pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        try {
            pixel.setColor(0xffd480ff);
            pixel.fill();
            return new Texture(pixel);
        } finally {
            pixel.dispose();
        }
    }

    private void drawHighlight(RoomMap.Box b) {
        float x = b.x() - 2;
        float y = b.y() - 2;
        float w = b.width() + 4;
        float h = b.height() + 4;
        batch.begin();
        batch.draw(highlightPixel, x, y, w, 1);
        batch.draw(highlightPixel, x, y + h - 1, w, 1);
        batch.draw(highlightPixel, x, y + 1, 1, h - 2);
        batch.draw(highlightPixel, x + w - 1, y + 1, 1, h - 2);
        batch.end();
    }

    private void verifyInteractionTurn(RoomMap room) {
        var p = room.player();
        var door = InteractionTargeting.select(room.interactables(), p.x(), p.y(), 0, -1).orElseThrow();
        var brazier = InteractionTargeting.select(room.interactables(), p.x(), p.y(), -1, 0).orElseThrow();
        if (!"door".equals(door.id()) || !"brazier".equals(brazier.id()) || door.prompt().equals(brazier.prompt())) {
            throw new IllegalStateException("Ashwick interaction prompt did not change after turning");
        }
        Gdx.app.log("Room", "Verified one interaction prompt at a time: " + door.prompt() + " -> " + brazier.prompt());
    }

    private void loadRoom(RoomMap.Spawn spawn) {
        var room = travel.room();
        if (mapRenderer != null) mapRenderer.dispose();
        mapRenderer = new OrthogonalTiledMapRenderer(room.map(), 1f, batch);
        depthRenderer = new RoomDepthRenderer(room.map());
        if (play != null) completedRoomTicks += play.ticks();
        swordSwing.cancel();
        play = new PlaySimulation(FootCollision.forRoom(room), spawn.x(), spawn.y(), this::stepRowan);
        selectedTarget = null;
        lastAction = "";
        lastFrameNanos = System.nanoTime();
        input.clearPresses();
    }

    private void verifyRoomTravel() {
        var route = new RoomTravel(assets.rooms(), RoomTravel.ENTRY);
        var outside = route.enter("door").orElseThrow();
        if (!outside.room().equals(RoomTravel.COURTYARD)
            || !outside.spawn().equals(route.room().spawns().get("from-entry"))
            || route.enter("courtyard-return").isPresent()) {
            throw new IllegalStateException("Courtyard arrival or re-entry lock did not work");
        }
        route.updatePosition(outside.spawn().x(), outside.spawn().y() - 26);
        var inside = route.enter("courtyard-return").orElseThrow();
        if (!inside.room().equals(RoomTravel.ENTRY)
            || !inside.spawn().equals(route.room().spawns().get("from-courtyard"))
            || route.enter("door").isPresent()) {
            throw new IllegalStateException("Named Ashwick return point or re-entry lock did not work");
        }
        Gdx.app.log("Room", "Verified courtyard round trip, named arrival spawns, and no immediate re-entry either way.");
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
            if (debug != null) debug.dispose();
            if (mapRenderer != null) mapRenderer.dispose();
            if (highlightPixel != null) highlightPixel.dispose();
            if (font != null) font.dispose();
        } finally {
            font = null;
            if (batch != null) batch.dispose();
            batch = null;
        }
        if (logLifecycle) Gdx.app.log("Rogueknight", "Disposed " + route + " screen resources.");
    }
}

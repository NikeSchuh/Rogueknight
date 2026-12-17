package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.DoubleSupplier;

/** One transient opening. Both exits use the bedroom position already written into the new save. */
public final class Prologue implements AutoCloseable {
    private static final String SCENE = "cinematics/nightmare.json";
    private static final String WAKE_POSE = "sprites/actors/rowan-wake.png";

    private final SaveSnapshot bedside;
    private final CutsceneScreen screen;
    private boolean finished;
    private boolean closed;

    public Prologue(RoomMap cottage, long seed, DoubleSupplier gain, float captionScale) throws IOException {
        var timeline = read();
        var room = Objects.requireNonNull(cottage, "Cottage room is missing");
        var spawn = room.player();
        validateBedside(timeline, room.height(), spawn);
        if (!FootCollision.forRoom(room).canStand(spawn.x(), spawn.y())) {
            throw new IllegalArgumentException("The cottage's bedside spawn is blocked");
        }
        bedside = SaveSlots.newRun(seed, RoomTravel.COTTAGE, spawn.x(), spawn.y());
        screen = new CutsceneScreen(timeline, ignored -> {}, () -> finished = true, ignored -> {}, gain, captionScale);
        screen.show();
    }

    static CutsceneTimeline read() throws IOException {
        try (var source = Prologue.class.getResourceAsStream("/" + SCENE)) {
            if (source == null) throw new IOException("Missing " + SCENE);
            return CutsceneLoader.read(new InputStreamReader(source, StandardCharsets.UTF_8), SCENE);
        }
    }

    static void validateBedside(CutsceneTimeline timeline, float cottageHeight, RoomMap.Spawn spawn) {
        var wake = timeline.view(timeline.durationTicks() - 1);
        var pose = wake.sprites().stream().filter(clip -> WAKE_POSE.equals(clip.asset())).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Nightmare does not end on Rowan's waking pose"));
        // The illustration and the Tiled room share a top-left origin; the room has extra rows below the image.
        float wakingY = cottageHeight - CutsceneTimeline.HEIGHT + pose.y();
        if (pose.row() != 0 || pose.x() != spawn.x() || wakingY != spawn.y()) {
            throw new IllegalArgumentException("Nightmare and playable cottage have different bedside positions");
        }
    }

    public SaveSnapshot bedside() { return bedside; }
    public boolean finished() { return finished; }

    public void render(float delta) { screen.render(delta); }
    public void pause() { screen.pause(); }
    public void resume() { screen.resume(); }

    @Override public void close() {
        if (closed) return;
        closed = true;
        try { screen.hide(); }
        finally { screen.dispose(); }
    }
}

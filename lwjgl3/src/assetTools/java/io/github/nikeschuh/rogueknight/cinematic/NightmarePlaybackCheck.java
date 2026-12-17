package io.github.nikeschuh.rogueknight.cinematic;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class NightmarePlaybackCheck extends ApplicationAdapter {
    private static final String SCRIPT = "cinematics/nightmare.json";
    private final String output;
    private final LinkedHashSet<String> shots = new LinkedHashSet<>();
    private final List<CutsceneScreen.PlayedCue> heard = new ArrayList<>();
    private CutsceneScreen screen;
    private CutsceneTimeline timeline;
    private int commits;
    private boolean finished;
    private boolean saved;

    private NightmarePlaybackCheck(String output) { this.output = output; }

    @Override public void create() {
        try (var source = Gdx.files.internal(SCRIPT).reader("UTF-8")) {
            timeline = CutsceneLoader.read(source, SCRIPT);
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        }
        screen = new CutsceneScreen(timeline, end -> commits++, () -> finished = true, heard::add);
        screen.show();
    }

    @Override public void render() {
        screen.render(Gdx.graphics.getDeltaTime());
        shots.add(screen.view().backdrop().asset());
        if (!saved && screen.tick() >= 574 && output != null) {
            var pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(),
                Gdx.graphics.getBackBufferHeight());
            var writer = new PixmapIO.PNG();
            try {
                writer.setFlipY(true);
                writer.write(Gdx.files.absolute(output), pixels);
            } catch (java.io.IOException error) {
                throw new IllegalStateException("Could not save framebuffer screenshot", error);
            } finally {
                writer.dispose();
                pixels.dispose();
            }
            saved = true;
        }
        if (!finished) return;
        var expected = timeline.backdrops().stream().map(CutsceneTimeline.Backdrop::asset).toList();
        if (!new ArrayList<>(shots).equals(expected) || commits != 1
            || !heard.stream().map(c -> c.cue().tick()).toList().equals(List.of(326, 474))
            || heard.stream().anyMatch(c -> c.soundId() < 0)) {
            throw new IllegalStateException("Expected six shots, a single ending and two audible bell cues: "
                + shots + " / " + heard);
        }
        Gdx.app.log("T124", "Played six authored shots and both bell cues; Rowan woke before a third.");
        Gdx.app.exit();
    }

    @Override public void dispose() { if (screen != null) screen.dispose(); }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Nightmare Playback");
        config.setWindowedMode(960, 540);
        config.setForegroundFPS(60);
        new Lwjgl3Application(new NightmarePlaybackCheck(args.length == 0 ? null : args[0]), config);
    }
}

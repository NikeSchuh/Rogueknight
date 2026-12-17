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
    private final LinkedHashSet<Integer> shots = new LinkedHashSet<>();
    private final List<CutsceneScreen.PlayedCue> heard = new ArrayList<>();
    private CutsceneScreen screen;
    private CutsceneTimeline timeline;
    private int commits;
    private boolean finished;
    private boolean sceneSaved;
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
        var view = screen.view();
        shots.add(view.backdrop().span().start());
        if (!sceneSaved && screen.tick() >= 325) {
            requireCastAndShadow(view);
            if (output != null) snapshot(output.replaceFirst("\\.png$", "") + "-seizure.png");
            sceneSaved = true;
        }
        if (output != null && !saved && screen.tick() >= 574) {
            snapshot(output);
            saved = true;
        }
        if (!finished) return;
        var expected = timeline.backdrops().stream().map(b -> b.span().start()).toList();
        if (!new ArrayList<>(shots).equals(expected) || commits != 1
            || !heard.stream().map(c -> c.cue().tick()).toList().equals(List.of(58, 326, 474))
            || heard.stream().anyMatch(c -> c.soundId() < 0)) {
            throw new IllegalStateException("Expected six shots, a single ending, reversed breath and two audible bell cues: "
                + shots + " / " + heard);
        }
        Gdx.app.log("T124", "Played six authored shots, reversed breath and two bell cues; Rowan woke in silence.");
        Gdx.app.exit();
    }

    private static void requireCastAndShadow(CutsceneTimeline.View view) {
        var active = view.sprites().stream().map(CutsceneTimeline.SpriteClip::asset).toList();
        if (active.size() != 3 || !active.get(0).endsWith("hearth-shadow.png")
            || !active.get(1).endsWith("elin-idle.png") || !active.get(2).endsWith("veyr-reach.png")) {
            throw new IllegalStateException("Expected shadow, Elin and Veyr in authored draw order: " + active);
        }
    }

    private static void snapshot(String path) {
        var pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(),
            Gdx.graphics.getBackBufferHeight());
        var writer = new PixmapIO.PNG();
        try {
            writer.setFlipY(true);
            writer.write(Gdx.files.absolute(path), pixels);
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Could not save framebuffer screenshot", error);
        } finally {
            writer.dispose();
            pixels.dispose();
        }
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

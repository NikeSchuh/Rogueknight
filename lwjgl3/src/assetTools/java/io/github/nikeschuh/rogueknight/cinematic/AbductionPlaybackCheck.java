package io.github.nikeschuh.rogueknight.cinematic;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class AbductionPlaybackCheck extends ApplicationAdapter {
    private final String output;
    private Abduction.Prop prop = Abduction.Prop.HANDBELL;
    private final LinkedHashSet<Integer> shots = new LinkedHashSet<>();
    private final List<CutsceneScreen.PlayedCue> heard = new ArrayList<>();
    private CutsceneScreen screen;
    private int commits;

    private AbductionPlaybackCheck(String output) { this.output = output; }

    @Override public void create() { createScreen(); }

    private void createScreen() {
        var path = prop.resource();
        try (var source = Gdx.files.internal(path).reader("UTF-8")) {
            screen = new CutsceneScreen(CutsceneLoader.read(source, path), end -> {
                if (end.flags().stream().noneMatch(flag -> flag.value().equals(prop.outcomeId()))) {
                    throw new IllegalStateException("The selected tool's clue was not committed");
                }
                commits++;
            }, this::finish, heard::add);
            screen.show();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override public void render() {
        if (screen == null) return;
        // Exact 60 Hz allows sampling the first contact frame without missing a shot.
        screen.render(1 / 60f);
        if (screen == null) return;
        shots.add(screen.view().backdrop().span().start());
        if (output != null && (screen.tick() == Abduction.THIRD_TOLL_TICK || screen.tick() == 529)) snapshot();
    }

    private void finish() {
        var expectedShots = List.of(0, 105, 228, Abduction.THIRD_TOLL_TICK, 453);
        var expectedTolls = List.of(59, 174, Abduction.THIRD_TOLL_TICK);
        if (!new ArrayList<>(shots).equals(expectedShots) || commits != 1
            || !heard.stream().map(c -> c.cue().tick()).toList().equals(expectedTolls)
            || heard.stream().anyMatch(c -> c.soundId() < 0)) {
            throw new IllegalStateException("Incorrect shots, tolls or ending: " + prop + " / " + shots + " / " + heard);
        }
        Gdx.app.log("T138", prop + ": five rendered shots; three audio cues; one matching clue commit.");
        screen.dispose();
        screen = null;
        if (prop == Abduction.Prop.CHALK) Gdx.app.exit();
        else {
            prop = Abduction.Prop.CHALK;
            shots.clear();
            heard.clear();
            commits = 0;
            Gdx.app.postRunnable(this::createScreen);
        }
    }

    private void snapshot() {
        var pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        var writer = new PixmapIO.PNG();
        try {
            writer.setFlipY(true);
            writer.write(Gdx.files.absolute(output).child(prop.name().toLowerCase(Locale.ROOT) + "-"
                + screen.tick() + ".png"), pixels);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        } finally {
            writer.dispose();
            pixels.dispose();
        }
    }

    @Override public void dispose() { if (screen != null) screen.dispose(); }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Real Abduction Playback");
        config.setWindowedMode(960, 540);
        config.setForegroundFPS(60);
        config.useVsync(false);
        new Lwjgl3Application(new AbductionPlaybackCheck(args.length == 0 ? null : args[0]), config);
    }
}

package io.github.nikeschuh.rogueknight.cinematic;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Plays and verifies the authored five-second fixture in a real desktop OpenGL/audio context. */
public final class CutsceneTimelineCheck extends ApplicationAdapter {
    private static final String FIXTURE = "cinematics/hearth-fixture.json";
    private final String output;
    private final List<CutsceneScreen.PlayedCue> heard = new ArrayList<>();
    private CutsceneScreen screen;
    private CutsceneTimeline timeline;
    private CutsceneEndState naturalEnd;
    private long pauseStarted;
    private int pausedTick;
    private boolean pauseChecked;
    private boolean finished;
    private long started;
    private int[] firstScene;
    private int[] secondScene;

    public CutsceneTimelineCheck(String output) { this.output = output; }

    @Override public void create() {
        try (var source = Gdx.files.internal(FIXTURE).reader(StandardCharsets.UTF_8.name())) {
            timeline = CutsceneLoader.read(source, FIXTURE);
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        screen = new CutsceneScreen(timeline, end -> {
            require(naturalEnd == null, "Natural ending committed twice");
            naturalEnd = end;
        }, () -> finished = true, heard::add);
        screen.show();
        started = System.nanoTime();
    }

    @Override public void render() {
        screen.render(Gdx.graphics.getDeltaTime());
        if (!pauseChecked && screen.tick() >= 85) {
            if (pauseStarted == 0) {
                pauseStarted = System.nanoTime();
                pausedTick = screen.tick();
                screen.setPlaybackPaused(true);
            } else {
                require(screen.tick() == pausedTick, "Manual pause let the timeline tick advance");
                if (System.nanoTime() - pauseStarted >= 180_000_000L) {
                    screen.setPlaybackPaused(false);
                    pauseChecked = true;
                }
            }
        }
        if (screen.tick() >= 60 && firstScene == null) {
            var view = screen.view();
            require(view.backdrop() != null && view.sprites().size() == 1, "Backdrop or Rowan missing");
            require(view.camera().centerX() == 232 && view.caption().text().startsWith("The hearth"), "First view unavailable");
            firstScene = snapshot("hearth-hold-01.png");
        }
        if (screen.tick() >= 182 && secondScene == null) {
            var view = screen.view();
            require(view.camera().centerX() == 264 && view.caption().text().startsWith("Yet the"), "Second view unavailable");
            secondScene = snapshot("hearth-hold-02.png");
        }
        if (finished) {
            double elapsed = (System.nanoTime() - started) / 1e9;
            require(screen.tick() == 300 && elapsed >= 4.7 && elapsed < 7.0, "Incorrect five-second duration: " + elapsed);
            require(pauseChecked && naturalEnd != null, "Manual pause or natural commit was not exercised");
            checkSkip(false);
            checkSkip(true);
            checkMutedLargeCaptions();
            require(firstScene != null && secondScene != null && !Arrays.equals(firstScene, secondScene),
                "Camera/caption change did not reach the framebuffer");
            require(heard.stream().map(played -> played.cue().tick()).toList().equals(List.of(0, 118, 222)),
                "Missing, duplicate, or unordered audio cues");
            require(heard.stream().allMatch(played -> played.soundId() >= 0), "Desktop audio playback was not accepted");
            System.out.printf("Played 300 ticks in %.2fs including manual pause; backdrop, Rowan, 2 holds/captions and cues [0,118,222] verified%n", elapsed);
            System.out.println("Advance and skips before/after the story cue produced the same single end-state commit.");
            Gdx.app.exit();
        } else if (System.nanoTime() - started > 8_000_000_000L) throw new IllegalStateException("Cutscene never finished");
    }

    private void checkSkip(boolean afterCue) {
        var outcomes = new ArrayList<CutsceneEndState>();
        var clips = new ArrayList<CutsceneScreen.PlayedCue>();
        int[] routed = {0};
        var variant = new CutsceneScreen(timeline, outcomes::add, () -> routed[0]++, clips::add);
        try {
            variant.show();
            variant.advanceBeat();
            require(variant.tick() == 150 && clips.isEmpty(), "Manual advance must land on the second caption without audio catch-up");
            if (afterCue) {
                variant.render(0);
                variant.render(2.22f);
                require(variant.tick() >= timeline.storyCue().tick() && variant.tick() < timeline.durationTicks(),
                    "Late skip did not cross the story cue");
            }
            int playedBeforeSkip = clips.size();
            variant.skip();
            variant.render(0);
            variant.skip();
            variant.render(0);
            require(outcomes.equals(List.of(naturalEnd)) && routed[0] == 1, "Skip did not share the natural ending");
            require(clips.size() == playedBeforeSkip, "Skip replayed an audio cue");
        } finally { variant.dispose(); }
    }

    private void checkMutedLargeCaptions() {
        var cues = new ArrayList<CutsceneScreen.PlayedCue>();
        var variant = new CutsceneScreen(timeline, ignored -> {}, () -> {}, cues::add,
            () -> 0, io.github.nikeschuh.rogueknight.access.AccessOptions.maximumTextScale());
        try {
            variant.show();
            variant.render(0);
            variant.render(1f);
            require(variant.view().caption() != null, "Largest caption missing");
            require(cues.size() == 1 && cues.get(0).soundId() == -1, "Muted cutscene started an audible sound");
            snapshot("hearth-large-caption.png");
        } finally { variant.dispose(); }
    }

    private int[] snapshot(String name) {
        int width = Gdx.graphics.getBackBufferWidth(), height = Gdx.graphics.getBackBufferHeight();
        var image = Pixmap.createFromFrameBuffer(0, 0, width, height);
        try {
            int[] sampled = new int[24];
            for (int i = 0; i < sampled.length; i++) sampled[i] = image.getPixel(width / 4 + i * 7, height / 2);
            long distinct = Arrays.stream(sampled).distinct().count();
            require(distinct >= 4, "Framebuffer lacks backdrop detail");
            if (output != null) {
                var writer = new PixmapIO.PNG();
                try {
                    writer.setFlipY(true);
                    writer.write(Gdx.files.absolute(output).child(name), image);
                } catch (java.io.IOException error) {
                    throw new IllegalStateException(error);
                } finally { writer.dispose(); }
            }
            return sampled;
        } finally { image.dispose(); }
    }

    @Override public void dispose() { if (screen != null) screen.dispose(); }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException(reason);
    }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight: five-second hearth cutscene");
        config.setWindowedMode(640, 360);
        config.setForegroundFPS(60);
        config.useVsync(false);
        new Lwjgl3Application(new CutsceneTimelineCheck(args.length == 0 ? null : args[0]), config);
    }
}

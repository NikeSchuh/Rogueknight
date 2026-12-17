package io.github.nikeschuh.rogueknight.cinematic;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ScreenUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;

/** Pixel-perfect cutscene playback; an owner may continue to another screen after completion. */
public final class CutsceneScreen extends ScreenAdapter {
    public record PlayedCue(CutsceneTimeline.AudioCue cue, long soundId) {}

    private final CutsceneTimeline timeline;
    private final CutscenePlayer player;
    private final Consumer<PlayedCue> playedCue;
    private final Runnable finished;
    private final Consumer<CutsceneEndState> commit;
    private final DoubleSupplier gain;
    private final float captionScale;
    private final GlyphLayout captionLayout = new GlyphLayout();
    private final Map<String, Texture> textures = new LinkedHashMap<>();
    private final Map<String, Sound> sounds = new LinkedHashMap<>();
    private final Matrix4 projection = new Matrix4();
    private SpriteBatch batch;
    private FrameBuffer pixels;
    private TextureRegion picture;
    private BitmapFont font;
    private Texture white;
    private boolean lifecyclePaused;
    private boolean clearResumeDelta = true;
    private boolean signaled;
    private double tickRemainder;

    public CutsceneScreen(CutsceneTimeline timeline, Runnable finished, Consumer<PlayedCue> playedCue) {
        this(timeline, ignored -> {}, finished, playedCue);
    }

    /** The owner may pass end -> end.commitTo(runProgress) before routing away. */
    public CutsceneScreen(CutsceneTimeline timeline, Consumer<CutsceneEndState> commit, Runnable finished,
                          Consumer<PlayedCue> playedCue) {
        this(timeline, commit, finished, playedCue, () -> 1, 1f);
    }

    public CutsceneScreen(CutsceneTimeline timeline, Consumer<CutsceneEndState> commit, Runnable finished,
                          Consumer<PlayedCue> playedCue, DoubleSupplier gain, float captionScale) {
        this.gain = Objects.requireNonNull(gain);
        if (!Float.isFinite(captionScale) || captionScale <= 0) throw new IllegalArgumentException("Invalid caption scale");
        this.captionScale = captionScale;
        this.timeline = Objects.requireNonNull(timeline);
        this.player = new CutscenePlayer(timeline);
        this.commit = Objects.requireNonNull(commit);
        this.finished = Objects.requireNonNull(finished);
        this.playedCue = Objects.requireNonNull(playedCue);
    }

    @Override public void show() {
        if (batch != null) return;
        try {
            for (var layer : timeline.backdrops()) texture(layer.asset());
            for (var clip : timeline.sprites()) {
                var sheet = texture(clip.asset());
                for (var frame : clip.frames()) {
                    if (((long) frame.column() + 1) * clip.width() > sheet.getWidth()
                        || ((long) clip.row() + 1) * clip.height() > sheet.getHeight())
                        throw new IllegalArgumentException("Clip frame outside " + clip.asset());
                }
            }
            for (var cue : timeline.audio()) sounds.computeIfAbsent(cue.asset(), a -> Gdx.audio.newSound(Gdx.files.internal(a)));
            batch = new SpriteBatch();
            pixels = new FrameBuffer(Pixmap.Format.RGBA8888, CutsceneTimeline.WIDTH, CutsceneTimeline.HEIGHT, false);
            font = new BitmapFont(Gdx.files.internal("ui/hud-small.fnt"));
            font.getData().setScale(captionScale);
            font.getRegion().getTexture().setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            var pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            try {
                pixmap.setColor(Color.WHITE);
                pixmap.fill();
                white = new Texture(pixmap);
            } finally { pixmap.dispose(); }
        } catch (RuntimeException error) {
            try { dispose(); }
            catch (RuntimeException cleanup) { error.addSuppressed(cleanup); }
            throw error;
        }
    }

    @Override public void render(float delta) {
        if (batch == null) return;
        if (!lifecyclePaused && !player.finished()) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) skip();
            else if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) advanceBeat();
            else if (Gdx.input.isKeyJustPressed(Input.Keys.P)) setPlaybackPaused(!player.paused());
        }
        if (!lifecyclePaused && !player.paused() && !player.finished()) {
            player.start(this::play);
            // The first frame displays tick zero while the next elapsed frames advance at 60 Hz.
            if (clearResumeDelta) clearResumeDelta = false;
            else if (Float.isFinite(delta) && delta > 0) {
                tickRemainder += (double) delta * CutsceneTimeline.TICKS_PER_SECOND;
                int ticks = (int) Math.min(Math.floor(tickRemainder), timeline.durationTicks());
                tickRemainder -= ticks;
                player.advance(ticks, this::play);
            }
        }
        drawScene(player.view());
        if (player.finished() && !signaled) {
            stopAudio();
            player.commitEndState(commit);
            signaled = true;
            finished.run();
        }
    }

    public CutsceneTimeline.View view() { return player.view(); }
    public int tick() { return player.tick(); }
    public void skip() {
        if (player.finished()) return;
        stopAudio();
        player.skip();
    }

    public void advanceBeat() {
        if (player.finished()) return;
        stopAudio();
        player.advanceBeat();
        tickRemainder = 0;
        clearResumeDelta = true;
    }

    public void setPlaybackPaused(boolean paused) {
        if (player.finished() || player.paused() == paused) return;
        player.setPaused(paused);
        clearResumeDelta = true;
        updateAudioPause();
    }

    @Override public void pause() {
        lifecyclePaused = true;
        updateAudioPause();
    }

    @Override public void resume() {
        lifecyclePaused = false;
        clearResumeDelta = true;
        updateAudioPause();
    }

    private void updateAudioPause() {
        for (Sound sound : sounds.values()) {
            if (lifecyclePaused || player.paused()) sound.pause();
            else sound.resume();
        }
    }

    @Override public void hide() { stopAudio(); }

    private Texture texture(String file) {
        return textures.computeIfAbsent(file, asset -> {
            var result = new Texture(Gdx.files.internal(asset));
            result.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            return result;
        });
    }

    private void play(CutsceneTimeline.AudioCue cue) {
        double mix = gain.getAsDouble();
        float level = Double.isFinite(mix) ? (float) Math.max(0, Math.min(1, mix)) * cue.gain() : 0f;
        playedCue.accept(new PlayedCue(cue, level > 0 ? sounds.get(cue.asset()).play(level) : -1));
    }

    private void stopAudio() { for (Sound sound : sounds.values()) sound.stop(); }

    private void drawScene(CutsceneTimeline.View frame) {
        int width = CutsceneTimeline.WIDTH, height = CutsceneTimeline.HEIGHT;
        int left = frame.camera() == null ? 0 : frame.camera().centerX() - width / 2;
        int bottom = frame.camera() == null ? 0 : frame.camera().centerY() - height / 2;
        pixels.begin();
        try {
            ScreenUtils.clear(0, 0, 0, 1);
            batch.setProjectionMatrix(projection.setToOrtho2D(left, bottom, width, height));
            batch.begin();
            try {
                var backdrop = frame.backdrop();
                if (backdrop != null) batch.draw(textures.get(backdrop.asset()), backdrop.x(), backdrop.y());
                for (var clip : frame.sprites()) {
                    int column = clip.frameAt(frame.tick()).column();
                    var sheet = textures.get(clip.asset());
                    batch.draw(sheet, clip.x() - clip.pivotX(), clip.y() - (clip.height() - clip.pivotY()),
                        clip.width(), clip.height(), column * clip.width(), clip.row() * clip.height(),
                        clip.width(), clip.height(), false, false);
                }
                if (frame.caption() != null) {
                    batch.setProjectionMatrix(projection.setToOrtho2D(0, 0, width, height));
                    captionLayout.setText(font, frame.caption().text(), Color.WHITE, width - 16, Align.center, true);
                    float band = Math.max(34, (float) Math.ceil(captionLayout.height) + 18);
                    batch.setColor(0, 0, 0, .8f);
                    batch.draw(white, 0, 4, width, band);
                    batch.setColor(Color.WHITE);
                    font.draw(batch, captionLayout, 8, 4 + band - 9);
                }
            } finally { batch.end(); }
        } finally { pixels.end(); }

        var color = pixels.getColorBufferTexture();
        if (picture == null || picture.getTexture() != color) {
            color.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            picture = new TextureRegion(color);
            picture.flip(false, true);
        }
        int realWidth = Gdx.graphics.getBackBufferWidth(), realHeight = Gdx.graphics.getBackBufferHeight();
        if (realWidth <= 0 || realHeight <= 0) return;
        float fit = Math.min((float) realWidth / width, (float) realHeight / height);
        float scale = fit >= 1 ? (int) fit : fit;
        int w = Math.round(width * scale), h = Math.round(height * scale);
        ScreenUtils.clear(0, 0, 0, 1);
        batch.setProjectionMatrix(projection.setToOrtho2D(0, 0, realWidth, realHeight));
        batch.begin();
        try { batch.draw(picture, (realWidth - w) / 2, (realHeight - h) / 2, w, h); }
        finally { batch.end(); }
    }

    @Override public void dispose() {
        var owned = new ArrayList<Disposable>();
        if (font != null) owned.add(font);
        if (white != null) owned.add(white);
        if (pixels != null) owned.add(pixels);
        if (batch != null) owned.add(batch);
        owned.addAll(sounds.values());
        owned.addAll(textures.values());
        batch = null; pixels = null; font = null; white = null; picture = null;
        sounds.clear();
        textures.clear();
        RuntimeException first = null;
        for (Disposable resource : owned) {
            try { resource.dispose(); }
            catch (RuntimeException failure) {
                if (first == null) first = failure;
                else first.addSuppressed(failure);
            }
        }
        if (first != null) throw first;
    }
}

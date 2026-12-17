package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import java.util.List;

/** Game-lifetime textures owned by AssetManager; title screens own only their playback clock. */
public final class TitleBackdrop {
    private final TitleBackdropData data;
    private final Texture base;
    private final List<Texture> frames;

    public TitleBackdrop(TitleBackdropData data, Texture base, List<Texture> frames) {
        this.data = data;
        this.base = base;
        this.frames = List.copyOf(frames);
        if (base.getWidth() != data.width() || base.getHeight() != data.height() || frames.size() != data.flame().frames().size()
            || frames.stream().anyMatch(frame -> frame.getWidth() != data.flame().width() || frame.getHeight() != data.flame().height())) {
            throw new IllegalArgumentException("Title backdrop textures do not match title/hearth.json");
        }
    }

    public void draw(Batch batch, int width, int height, double elapsedMs) {
        var layout = data.fit(width, height);
        float scale = layout.scale();
        batch.draw(base, layout.x(), layout.y(), data.width() * scale, data.height() * scale);
        var flame = data.flame();
        batch.draw(frames.get(flame.frameAt((long) elapsedMs)), layout.x() + flame.x() * scale,
            layout.y() + (data.height() - flame.y() - flame.height()) * scale, flame.width() * scale, flame.height() * scale);
    }

    public int loopMs() { return data.flame().durationMs(); }
}

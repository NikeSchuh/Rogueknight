package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.util.EnumMap;

public final class PixelEffects {
    public enum Kind {
        TORCH("torch-flame"), EMBERS("drifting-embers"), COLD_SPARKS("cold-sparks"), DUST("dust"),
        ARROW_TRAIL("arrow-trail"), SACRED_IMPACT("sacred-impact"), SPRING_SNAP("spring-snap");
        final String basename;
        Kind(String basename) { this.basename = basename; }
        String stem() { return "sprites/effects/" + basename; }
    }

    private record Sheet(PixelEffectData data, TextureRegion[] frames) {}
    private final EnumMap<Kind, Sheet> sheets = new EnumMap<>(Kind.class);

    static void queue(AssetManager manager, TextureLoader.TextureParameter nearest) {
        for (var kind : Kind.values()) manager.load(kind.stem() + ".png", Texture.class, nearest);
    }

    PixelEffects(AssetManager manager) {
        for (var kind : Kind.values()) {
            String stem = kind.stem(), meta = stem + ".json";
            var texture = manager.get(stem + ".png", Texture.class);
            var data = PixelEffectData.parse(meta, Gdx.files.classpath(meta).readString("UTF-8"),
                texture.getWidth(), texture.getHeight());
            if (!data.id().value().equals("rogueknight:effect/" + kind.basename)) {
                throw new IllegalArgumentException(meta + ": mismatched effect ID " + data.id());
            }
            sheets.put(kind, new Sheet(data, TextureRegion.split(texture, data.cellSize(), data.cellSize())[0]));
        }
    }

    public int durationMs(Kind kind) { return sheets.get(kind).data().durationMs(); }

    public void draw(SpriteBatch batch, Kind kind, float x, float y, long ageMs, boolean loop) {
        var sheet = sheets.get(kind);
        var data = sheet.data();
        int column = data.columnAt(ageMs, loop);
        if (column >= 0) batch.draw(sheet.frames()[column], Math.round(x) - data.pivotX(),
            Math.round(y) + data.pivotY() - data.cellSize());
    }

    public void drawRotated(SpriteBatch batch, Kind kind, float x, float y, long ageMs, float degrees) {
        var sheet = sheets.get(kind);
        var data = sheet.data();
        int column = data.columnAt(ageMs, false);
        if (column < 0) return;
        int cell = data.cellSize(), py = cell - data.pivotY();
        batch.draw(sheet.frames()[column], Math.round(x) - data.pivotX(), Math.round(y) - py,
            data.pivotX(), py, cell, cell, 1, 1, degrees);
    }

}

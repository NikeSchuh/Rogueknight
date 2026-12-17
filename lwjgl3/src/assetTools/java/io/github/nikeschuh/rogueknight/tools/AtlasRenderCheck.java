package io.github.nikeschuh.rogueknight.tools;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.badlogic.gdx.utils.ScreenUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** Explicit desktop check; the core test suite remains headless. */
public final class AtlasRenderCheck extends ApplicationAdapter {
    private static final int SIZE = 8;
    private static final int RED = 0xff0000ff;
    private static final int BLUE = 0x0000ffff;
    private final Path atlasFile;
    private TextureAtlas atlas;
    private SpriteBatch batch;

    private AtlasRenderCheck(Path atlasFile) {
        this.atlasFile = atlasFile;
    }

    public static void main(String[] args) throws IOException {
        var root = Path.of(args[0]);
        Files.createDirectories(root);
        var fixture = Files.createTempDirectory(root, "adjacent-");
        var input = Files.createDirectory(fixture.resolve("input"));
        writeSprite(input.resolve("red.png"), RED);
        writeSprite(input.resolve("blue.png"), BLUE);
        var output = fixture.resolve("packed");
        AtlasPacker.pack(input, output, "adjacent");

        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Atlas Verification");
        config.setWindowedMode(64, 64);
        config.setHdpiMode(HdpiMode.Pixels);
        config.setResizable(false);
        config.disableAudio(true);
        new Lwjgl3Application(new AtlasRenderCheck(output.resolve("adjacent.atlas")), config);
    }

    private static void writeSprite(Path path, int rgba) throws IOException {
        var image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) image.setRGB(x, y, Integer.rotateRight(rgba, 8));
        }
        if (!ImageIO.write(image, "png", path.toFile())) throw new IOException("PNG writer unavailable");
    }

    @Override
    public void create() {
        atlas = new TextureAtlas(new FileHandle(atlasFile.toFile()));
        batch = new SpriteBatch();
        batch.getProjectionMatrix().setToOrtho2D(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override
    public void render() {
        var red = Objects.requireNonNull(atlas.findRegion("red"));
        var blue = Objects.requireNonNull(atlas.findRegion("blue"));
        var page = red.getTexture();
        require(page == blue.getTexture(), "Fixture sprites must share one atlas page");
        require(page.getMinFilter() == TextureFilter.Nearest && page.getMagFilter() == TextureFilter.Nearest,
            "Packed page must use nearest min and mag filtering");

        verifyExtrusion(red, RED);
        verifyExtrusion(blue, BLUE);
        ScreenUtils.clear(0, 0, 0, 1);
        batch.begin();
        int bottom = 0;
        for (int scale : new int[]{1, 2, 4}) {
            int side = SIZE * scale;
            batch.draw(red, 0, bottom, side, side);
            batch.draw(blue, side, bottom, side, side);
            bottom += side;
        }
        batch.end();

        var pixels = Pixmap.createFromFrameBuffer(0, 0, 64, 64);
        try {
            int band = 0;
            for (int scale : new int[]{1, 2, 4}) {
                int side = SIZE * scale;
                for (int y = 0; y < side; y++) {
                    for (int x = 0; x < 2 * side; x++) {
                        int actual = pixels.getPixel(x, band + y);
                        require(actual == (x < side ? RED : BLUE),
                            "Color bleed at " + scale + "x, sprite band pixel (" + x + ", " + y + ")");
                    }
                }
                band += side;
            }
        } finally {
            pixels.dispose();
        }
        Gdx.app.log("Atlas", "Verified extruded edges and no color bleed at 1x, 2x, and 4x.");
        Gdx.app.exit();
    }

    private void verifyExtrusion(TextureAtlas.AtlasRegion region, int expected) {
        var image = new Pixmap(new FileHandle(atlasFile.getParent().resolve("adjacent.png").toFile()));
        try {
            int left = region.getRegionX();
            int top = region.getRegionY();
            for (int offset = 0; offset < SIZE; offset++) {
                require(image.getPixel(left - 1, top + offset) == expected, "Missing left edge extrusion");
                require(image.getPixel(left + SIZE, top + offset) == expected, "Missing right edge extrusion");
                require(image.getPixel(left + offset, top - 1) == expected, "Missing top edge extrusion");
                require(image.getPixel(left + offset, top + SIZE) == expected, "Missing bottom edge extrusion");
            }
        } finally {
            image.dispose();
        }
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    @Override
    public void dispose() {
        if (batch != null) batch.dispose();
        if (atlas != null) atlas.dispose();
    }
}

package io.github.nikeschuh.rogueknight.tools;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.tools.texturepacker.TexturePacker;

import java.nio.file.Files;
import java.nio.file.Path;

public final class AtlasPacker {
    private AtlasPacker() {}

    public static void main(String[] args) {
        if (args.length != 3) throw new IllegalArgumentException("Expected input directory, output directory, and atlas name");
        pack(Path.of(args[0]), Path.of(args[1]), args[2]);
    }

    static void pack(Path input, Path output, String name) {
        if (!Files.isDirectory(input)) throw new IllegalArgumentException("Atlas input is not a directory: " + input);
        if (!name.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("Invalid atlas name: " + name);
        if (output.toAbsolutePath().normalize().startsWith(input.toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("Atlas output must be outside the input directory");
        }

        var settings = new TexturePacker.Settings();
        settings.paddingX = 4;
        settings.paddingY = 4;
        settings.edgePadding = true;
        settings.duplicatePadding = true;
        settings.stripWhitespaceX = false;
        settings.stripWhitespaceY = false;
        settings.rotation = false;
        settings.filterMin = Texture.TextureFilter.Nearest;
        settings.filterMag = Texture.TextureFilter.Nearest;
        TexturePacker.process(settings, input.toAbsolutePath().toString(), output.toAbsolutePath().toString(), name);
    }
}

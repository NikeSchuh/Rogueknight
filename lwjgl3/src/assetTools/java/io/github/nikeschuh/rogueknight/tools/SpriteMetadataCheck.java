package io.github.nikeschuh.rogueknight.tools;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator;
import io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator.AtlasBounds;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SpriteMetadataCheck {
    private SpriteMetadataCheck() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 3) throw new IllegalArgumentException("Expected atlas path, region name, and metadata path");
        var atlasFile = new FileHandle(Path.of(args[0]).toFile());
        var metadata = Path.of(args[2]);
        var atlas = new TextureAtlasData(atlasFile, atlasFile.parent(), false);
        com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData.Region selected = null;
        for (var region : atlas.getRegions()) {
            if (!region.name.equals(args[1])) continue;
            if (selected != null) throw new IllegalArgumentException("Ambiguous atlas region: " + args[1]);
            selected = region;
        }
        if (selected == null) throw new IllegalArgumentException("Atlas region not found: " + args[1]);

        var image = ImageIO.read(selected.page.textureFile.file());
        if (image == null) throw new IllegalArgumentException("Unreadable atlas image: " + selected.page.textureFile);
        var bounds = new AtlasBounds(selected.left, selected.top, selected.width, selected.height,
            image.getWidth(), image.getHeight(), selected.rotate || selected.degrees != 0
            || selected.originalWidth != selected.width || selected.originalHeight != selected.height
            || selected.offsetX != 0 || selected.offsetY != 0);
        boolean attack = args[1].contains("-attack-") || args[1].startsWith("attack-");
        var errors = SpriteMetadataValidator.validate(Files.readString(metadata), bounds, attack);
        if (!errors.isEmpty()) {
            System.err.println("Rejected " + metadata.getFileName() + " for " + args[1] + ":");
            for (var error : errors) System.err.println("  " + error);
            System.exit(1);
        }
        System.out.println("Validated " + metadata.getFileName() + " against atlas region " + args[1]);
    }
}

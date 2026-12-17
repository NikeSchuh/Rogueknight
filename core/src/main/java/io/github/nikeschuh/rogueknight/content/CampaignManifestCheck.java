package io.github.nikeschuh.rogueknight.content;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CampaignManifestCheck {
    private CampaignManifestCheck() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) throw new IllegalArgumentException("Expected manifest path and development or release");
        var mode = switch (args[1]) {
            case "development" -> CampaignManifestValidator.Mode.DEVELOPMENT;
            case "release" -> CampaignManifestValidator.Mode.RELEASE;
            default -> throw new IllegalArgumentException("Unknown campaign mode: " + args[1]);
        };
        var file = Path.of(args[0]);
        var errors = CampaignManifestValidator.validate(file.toString(), Files.readString(file), mode);
        if (!errors.isEmpty()) {
            for (var error : errors) System.err.println(error);
            System.exit(1);
        }
        System.out.println("Validated campaign manifest in " + args[1] + " mode: " + file.getFileName());
    }
}

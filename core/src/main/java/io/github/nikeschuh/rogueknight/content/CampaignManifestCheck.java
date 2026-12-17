package io.github.nikeschuh.rogueknight.content;

import io.github.nikeschuh.rogueknight.equipment.ItemCatalog;
import io.github.nikeschuh.rogueknight.world.ThreatTiers;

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
        var manifest = Files.readString(file);
        var errors = CampaignManifestValidator.validate(file.toString(), manifest, mode);
        if (!errors.isEmpty()) {
            for (var error : errors) System.err.println(error);
            System.exit(1);
        }
        var routeFile = file.resolveSibling("campaign-route.json");
        if (Files.exists(routeFile)) {
            try {
                var route = CampaignRoute.load(routeFile.toString(), Files.readString(routeFile));
                route.verifyPlayablePredecessor(file.toString(), manifest);
                System.out.println("Validated " + route.regions().size() + " ordered campaign regions and their reserved IDs.");
                var threatFile = file.resolveSibling("threat-tiers.json");
                if (Files.exists(threatFile)) {
                    var tiers = ThreatTiers.read(threatFile.toString(), Files.readString(threatFile), route);
                    System.out.println("Validated " + tiers.tiers().size() + " ordered campaign threat tiers.");
                }
            } catch (IllegalArgumentException badRoute) {
                System.err.println(badRoute.getMessage());
                System.exit(1);
            }
        }
        var items = ItemCatalog.loadBundled();
        System.out.println("Validated " + items.size() + " item templates.");
        System.out.println("Validated campaign manifest in " + args[1] + " mode: " + file.getFileName());
    }
}

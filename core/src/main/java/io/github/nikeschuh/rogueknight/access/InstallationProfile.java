package io.github.nikeschuh.rogueknight.access;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Accessibility follows a desktop installation, not an individual save or the working directory. */
public final class InstallationProfile {
    private InstallationProfile() {}

    public static String preferenceName(Path codeLocation) {
        Path location = codeLocation.toAbsolutePath().normalize();
        try { location = location.toRealPath(); } catch (IOException ignored) { }
        Path identity = location;
        if (!Files.isDirectory(location) && location.getFileName().toString().endsWith(".jar")) {
            Path parent = location.getParent();
            identity = parent.getFileName() != null && parent.getFileName().toString().equals("lib")
                && parent.getParent() != null ? parent.getParent() : parent;
        }
        var stable = UUID.nameUUIDFromBytes(identity.toString().getBytes(StandardCharsets.UTF_8));
        return "rogueknight-access-" + stable;
    }
}

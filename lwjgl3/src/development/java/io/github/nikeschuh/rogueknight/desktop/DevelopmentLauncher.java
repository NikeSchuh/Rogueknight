package io.github.nikeschuh.rogueknight.desktop;

import java.util.Arrays;
import java.nio.file.Files;
import java.io.IOException;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveStore;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

public final class DevelopmentLauncher {
    private DevelopmentLauncher() {}

    public static void main(String[] args) {
        boolean visible = Arrays.asList(args).contains("--debug-overlay");
        boolean failWorldShader = Arrays.asList(args).contains("--fail-world-shader");
        if (Arrays.asList(args).contains("--preview-cottage")) {
            try {
                var demo = Files.createTempDirectory("rogueknight-cottage-").resolve("slot.json");
                new SaveStore(demo).write(SaveSlots.newRun(1, RoomTravel.COTTAGE, 120, 60));
                args = Arrays.copyOf(args, args.length + 1);
                // Keep the user's existing saves out of the preview, even if --save was supplied.
                args[args.length - 1] = "--save=" + demo;
            } catch (IOException error) {
                throw new IllegalStateException("Could not make a disposable cottage save", error);
            }
        }
        DesktopLauncher.launch(args, () -> new DevelopmentOverlay(visible, failWorldShader));
    }
}

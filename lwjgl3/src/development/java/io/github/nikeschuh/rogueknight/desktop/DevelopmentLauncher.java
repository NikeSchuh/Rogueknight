package io.github.nikeschuh.rogueknight.desktop;

import java.util.Arrays;

public final class DevelopmentLauncher {
    private DevelopmentLauncher() {}

    public static void main(String[] args) {
        boolean visible = Arrays.asList(args).contains("--debug-overlay");
        DesktopLauncher.launch(args, () -> new DevelopmentOverlay(visible));
    }
}

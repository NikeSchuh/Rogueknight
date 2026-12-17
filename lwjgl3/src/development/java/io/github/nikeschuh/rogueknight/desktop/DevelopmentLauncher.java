package io.github.nikeschuh.rogueknight.desktop;

import java.util.Arrays;

public final class DevelopmentLauncher {
    private DevelopmentLauncher() {}

    public static void main(String[] args) {
        boolean visible = Arrays.asList(args).contains("--debug-overlay");
        boolean failWorldShader = Arrays.asList(args).contains("--fail-world-shader");
        DesktopLauncher.launch(args, () -> new DevelopmentOverlay(visible, failWorldShader));
    }
}

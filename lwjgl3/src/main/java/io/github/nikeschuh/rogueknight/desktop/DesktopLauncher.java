package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import io.github.nikeschuh.rogueknight.RogueknightGame;

import java.util.Arrays;

public final class DesktopLauncher {
    private DesktopLauncher() {}

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight");
        config.setWindowedMode(960, 540);
        config.useVsync(true);
        var smokeTest = Arrays.asList(args).contains("--smoke");
        var simulateMissing = Arrays.asList(args).contains("--missing-development-texture");
        new Lwjgl3Application(new RogueknightGame(smokeTest, simulateMissing), config);
    }
}

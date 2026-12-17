package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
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
        var game = new RogueknightGame(smokeTest, simulateMissing);
        config.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override public void focusLost() { game.windowFocused(false); }
            @Override public void focusGained() { game.windowFocused(true); }
        });
        new Lwjgl3Application(game, config);
    }
}

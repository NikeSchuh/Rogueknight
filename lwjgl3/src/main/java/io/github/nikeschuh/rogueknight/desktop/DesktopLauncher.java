package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import io.github.nikeschuh.rogueknight.RogueknightGame;
import io.github.nikeschuh.rogueknight.screen.PlayDebugView;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class DesktopLauncher {
    private DesktopLauncher() {}

    public static void main(String[] args) {
        launch(args, () -> null);
    }

    static void launch(String[] args, Supplier<PlayDebugView> debugFactory) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight");
        config.setWindowedMode(960, 540);
        config.useVsync(true);
        var smokeTest = Arrays.asList(args).contains("--smoke");
        var simulateMissing = Arrays.asList(args).contains("--missing-development-texture");
        LongSupplier seeds = () -> ThreadLocalRandom.current().nextLong();
        for (String arg : args) {
            if (arg.startsWith("--seed=")) {
                long fixedSeed = Long.parseLong(arg.substring("--seed=".length()));
                seeds = () -> fixedSeed;
            }
        }
        var game = new RogueknightGame(smokeTest, simulateMissing, seeds, debugFactory);
        config.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override public void focusLost() { game.windowFocused(false); }
            @Override public void focusGained() { game.windowFocused(true); }
        });
        new Lwjgl3Application(game, config);
    }
}

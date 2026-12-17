package io.github.nikeschuh.rogueknight.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import io.github.nikeschuh.rogueknight.RogueknightGame;
import io.github.nikeschuh.rogueknight.access.InstallationProfile;
import io.github.nikeschuh.rogueknight.screen.PlayDebugView;

import java.util.Arrays;
import java.nio.file.Path;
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
        config.setWindowSizeLimits(io.github.nikeschuh.rogueknight.ui.DialoguePanel.MIN_DESKTOP_WIDTH,
            io.github.nikeschuh.rogueknight.ui.DialoguePanel.MIN_DESKTOP_HEIGHT, -1, -1);
        config.useVsync(true);
        if (Arrays.asList(args).contains("--audio-smoke")) {
            new Lwjgl3Application(new AudioBusCheck(), config);
            return;
        }
        if (Arrays.asList(args).contains("--audio-crowd-smoke")) {
            new Lwjgl3Application(new AudioCrowdCheck(), config);
            return;
        }
        var smokeTest = Arrays.asList(args).contains("--smoke");
        var simulateMissing = Arrays.asList(args).contains("--missing-development-texture");
        Path savePath = Path.of(System.getProperty("user.home"), ".rogueknight", "saves", "slot.json");
        LongSupplier seeds = () -> ThreadLocalRandom.current().nextLong();
        for (String arg : args) {
            if (arg.startsWith("--save=")) savePath = Path.of(arg.substring("--save=".length()));
            else if (arg.startsWith("--seed=")) {
                long fixedSeed = Long.parseLong(arg.substring("--seed=".length()));
                seeds = () -> fixedSeed;
            }
        }
        var halfSpeed = Arrays.asList(args).contains("--half-speed");
        var game = new RogueknightGame(smokeTest, simulateMissing, halfSpeed, seeds, debugFactory, savePath, accessibilityProfile());
        config.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override public boolean closeRequested() { return game.windowCloseRequested(); }
            @Override public void focusLost() { game.windowFocused(false); }
            @Override public void focusGained() { game.windowFocused(true); }
        });
        new Lwjgl3Application(game, config);
    }

    private static String accessibilityProfile() {
        try {
            var codeSource = DesktopLauncher.class.getProtectionDomain().getCodeSource();
            return InstallationProfile.preferenceName(Path.of(codeSource.getLocation().toURI()));
        } catch (Exception unavailable) {
            return InstallationProfile.preferenceName(Path.of(System.getProperty("user.dir")));
        }
    }
}

package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static io.github.nikeschuh.rogueknight.animation.ActorFacing.*;
import static org.junit.jupiter.api.Assertions.*;

final class RowanAssetsTest {
    private record Sheet(BufferedImage image, ActorClipData data) {}

    private static Sheet load(String clip, int frames) throws IOException {
        var path = "/sprites/actors/rowan-" + clip;
        try (var png = RowanAssetsTest.class.getResourceAsStream(path + ".png");
             var json = RowanAssetsTest.class.getResourceAsStream(path + ".json")) {
            assertNotNull(png, path + ".png");
            assertNotNull(json, path + ".json");
            var image = ImageIO.read(png);
            var data = ActorClipData.parseLoop(path + ".json", new String(json.readAllBytes(), StandardCharsets.UTF_8),
                image.getWidth(), image.getHeight(), frames);
            return new Sheet(image, data);
        }
    }

    @Test
    void shippedRowsContainDistinctTransparentPixelArtFrames() throws IOException {
        for (var sheet : List.of(load("idle", 2), load("travel", 4))) {
            var image = sheet.image();
            var data = sheet.data();
            assertTrue(image.getColorModel().hasAlpha());
            assertEquals(96, image.getHeight());
            for (var facing : List.of(SOUTH, WEST, NORTH)) {
                var seen = new HashSet<Integer>();
                int size = data.cellSize();
                for (int i = 0; i < data.clip(facing).frames().size(); i++) {
                    int[] pixels = image.getRGB(data.column(facing, i) * size, facing.row() * size,
                        size, size, null, 0, size);
                    assertTrue(seen.add(Arrays.hashCode(pixels)), facing + " frame " + i);
                    assertTrue(Arrays.stream(pixels).anyMatch(p -> (p >>> 24) == 255));
                    for (int k = 0; k < size; k++) {
                        assertEquals(0, pixels[k] >>> 24);
                        assertEquals(0, pixels[(size - 1) * size + k] >>> 24);
                        assertEquals(0, pixels[k * size] >>> 24);
                        assertEquals(0, pixels[k * size + size - 1] >>> 24);
                    }
                }
            }
        }
    }

    @Test
    void eastReusesWestTimingAndColumnsButMirrorsWeaponAnchors() throws IOException {
        for (var sheet : List.of(load("idle", 2), load("travel", 4))) {
            var data = sheet.data();
            assertSame(data.clip(WEST), data.clip(EAST));
            assertEquals(WEST.row(), EAST.row());
            assertEquals(new ActorClipData.Point(16, 4), data.pivot(WEST));
            assertEquals(data.pivot(WEST), data.pivot(EAST));
            for (int i = 0; i < data.clip(WEST).frames().size(); i++) {
                assertEquals(data.column(WEST, i), data.column(EAST, i));
                var west = data.anchor(WEST, i, "weapon");
                var east = data.anchor(EAST, i, "weapon");
                assertEquals(32, west.x() + east.x());
                assertEquals(west.y(), east.y());
            }
        }
    }

    @Test
    void fixedTicksAnimateBothClipsAndStoppingPreservesFacing() throws IOException {
        var rowan = new ActorLocomotion(load("idle", 2).data(), load("travel", 4).data());
        var play = new PlaySimulation(null, 0, 0, rowan::step);
        assertEquals(new ActorLocomotion.Pose(SOUTH, false, 0), rowan.pose());
        var frames = new HashSet<Integer>();
        for (int i = 0; i < 24; i++) {
            play.step(1, 0);
            frames.add(rowan.pose().index());
        }
        assertEquals(EAST, rowan.pose().facing());
        assertTrue(rowan.pose().moving());
        assertEquals(new HashSet<>(List.of(0, 1, 2, 3)), frames);
        assertEquals(0, rowan.pose().index(), "400 ms completes one travel loop");

        play.step(0, 0);
        assertEquals(new ActorLocomotion.Pose(EAST, false, 0), rowan.pose());
        for (int i = 0; i < 38; i++) play.step(0, 0);
        assertEquals(new ActorLocomotion.Pose(EAST, false, 1), rowan.pose());
        play.step(-1, 1);
        assertEquals(new ActorLocomotion.Pose(NORTH, true, 0), rowan.pose());
    }

    @Test
    void blockedMovementFacesTheWallButDoesNotPlayTravel() throws IOException {
        var rowan = new ActorLocomotion(load("idle", 2).data(), load("travel", 4).data());
        var play = new PlaySimulation(new FootCollision(96, 96, List.of()), 8, 48, rowan::step);
        play.step(-1, 0);
        assertEquals(8, play.x());
        assertEquals(new ActorLocomotion.Pose(WEST, false, 0), rowan.pose());
        play.step(1, 0);
        assertTrue(play.x() > 8);
        assertEquals(new ActorLocomotion.Pose(EAST, true, 0), rowan.pose());
    }
}

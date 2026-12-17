package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.animation.ReactionPlayer.Kind;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;

import static io.github.nikeschuh.rogueknight.animation.ActorFacing.*;
import static io.github.nikeschuh.rogueknight.animation.ReactionPlayer.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

final class RowanReactionsTest {
    private record Sheet(BufferedImage image, ActorClipData metadata) {}

    private Sheet load(Kind kind) throws IOException {
        var path = "/sprites/actors/rowan-" + kind.name().toLowerCase(java.util.Locale.ROOT);
        try (var png = getClass().getResourceAsStream(path + ".png");
             var json = getClass().getResourceAsStream(path + ".json")) {
            assertNotNull(png);
            assertNotNull(json);
            var image = ImageIO.read(png);
            return new Sheet(image, ActorClipData.parseReaction(path, new String(json.readAllBytes(), StandardCharsets.UTF_8),
                image.getWidth(), image.getHeight(), kind));
        }
    }

    private ReactionPlayer player() throws IOException {
        var clips = new EnumMap<Kind, ActorClipData>(Kind.class);
        for (var kind : Kind.values()) clips.put(kind, load(kind).metadata());
        return new ReactionPlayer(clips);
    }

    @Test
    void eachFrameHasCobaltHighlightsAndAllClipsShareTheFootPivot() throws IOException {
        for (var kind : Kind.values()) {
            var sheet = load(kind);
            assertTrue(sheet.image().getColorModel().hasAlpha());
            for (var facing : List.of(SOUTH, WEST, NORTH)) {
                var clip = sheet.metadata().clip(facing);
                assertEquals(kind.frames(), clip.frames().size());
                assertFalse(clip.looping());
                assertEquals(new ActorClipData.Point(16, 4), sheet.metadata().pivot(facing));
                var seen = new HashSet<Integer>();
                for (int i = 0; i < kind.frames(); i++) {
                    int[] pixels = sheet.image().getRGB(sheet.metadata().column(facing, i) * 32,
                        facing.row() * 32, 32, 32, null, 0, 32);
                    assertTrue(seen.add(Arrays.hashCode(pixels)));
                    // Saturated blue highlights separated from the dark #20242c floor sample.
                    assertTrue(Arrays.stream(pixels).anyMatch(RowanReactionsTest::brightCobalt),
                        kind + " " + facing + " " + i + " needs a visible mantle");
                }
            }
            assertSame(sheet.metadata().clip(WEST), sheet.metadata().clip(EAST));
            assertEquals(sheet.metadata().pivot(WEST), sheet.metadata().pivot(EAST));
        }
    }

    private static boolean brightCobalt(int argb) {
        int r = argb >> 16 & 255;
        int g = argb >> 8 & 255;
        int b = argb & 255;
        return (argb >>> 24) == 255 && b >= 115 && b > r + 39 && b > g + 22;
    }

    @Test
    void dodgeAndStaggerPlayOnceAndReturnToLocomotion() throws IOException {
        for (var kind : List.of(DODGE, STAGGER)) {
            var clip = player();
            assertTrue(clip.start(kind, EAST));
            var frames = new HashSet<Integer>();
            for (int i = 0; i < 120 && clip.active(); i++) {
                frames.add(clip.frameIndex());
                assertEquals(EAST, clip.facing());
                assertFalse(clip.start(kind, NORTH));
                clip.step();
            }
            assertEquals(kind.frames(), frames.size());
            assertFalse(clip.active());
        }
    }

    @Test
    void staggerAndFallCanInterruptButFallHoldsUntilReset() throws IOException {
        var clip = player();
        assertTrue(clip.start(DODGE, NORTH));
        assertTrue(clip.start(STAGGER, NORTH));
        assertFalse(clip.start(DODGE, SOUTH));
        assertTrue(clip.start(FALL, NORTH));
        for (int i = 0; i < 120; i++) clip.step();
        assertEquals(FALL, clip.kind());
        assertEquals(2, clip.frameIndex());
        assertFalse(clip.start(STAGGER, WEST));
        clip.reset();
        assertFalse(clip.active());
        assertTrue(clip.start(DODGE, WEST));
    }
}

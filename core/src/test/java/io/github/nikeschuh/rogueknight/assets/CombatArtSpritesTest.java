package io.github.nikeschuh.rogueknight.assets;

import io.github.nikeschuh.rogueknight.animation.ActorClipData;
import io.github.nikeschuh.rogueknight.animation.ActorClipData.ActionArt;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.ClipPlayer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CombatArtSpritesTest {
    @Test void bowFacingRowsMirrorAnchorsAndEmitOneRelease() throws Exception {
        var draw = verifySheet(ActionArt.BOW_DRAW);
        var hold = verifySheet(ActionArt.BOW_HOLD);
        var loose = verifySheet(ActionArt.BOW_LOOSE);
        for (var facing : ActorFacing.values()) {
            assertFalse(draw.clip(facing).looping());
            assertTrue(hold.clip(facing).looping());
            var player = new ClipPlayer(loose.clip(facing));
            assertEquals(List.of(new ClipPlayer.FrameEvent(1, "release")), player.advanceMillis(2_000));
            assertTrue(player.complete());
            assertTrue(player.advanceMillis(2_000).isEmpty());
        }
    }

    @Test void focusAndDeviceUseDistinctHandAndGroundAnchorsAndCorrectEvents() throws Exception {
        for (var art : List.of(ActionArt.FOCUS_CAST, ActionArt.DEVICE_PLACE)) {
            var data = verifySheet(art);
            for (var facing : ActorFacing.values()) {
                var clip = data.clip(facing);
                assertFalse(clip.looping());
                for (int i = 0; i < clip.frames().size(); i++) {
                    assertNotEquals(data.anchor(facing, i, "hand"), data.anchor(facing, i, "ground"));
                }
                var trigger = art == ActionArt.FOCUS_CAST ? "focus-ready" : "device-contact";
                assertEquals(List.of(new ClipPlayer.FrameEvent(1, trigger)), new ClipPlayer(clip).advanceMillis(2_000));
            }
        }
    }

    private ActorClipData verifySheet(ActionArt art) throws Exception {
        String stem = "/sprites/actors/" + art.basename;
        try (var png = getClass().getResourceAsStream(stem + ".png");
             var metadata = getClass().getResourceAsStream(stem + ".json")) {
            assertNotNull(png, stem);
            assertNotNull(metadata, stem);
            var sheet = ImageIO.read(png);
            var data = ActorClipData.parseAction(stem, new String(metadata.readAllBytes(), StandardCharsets.UTF_8),
                sheet.getWidth(), sheet.getHeight(), art);
            assertTrue(sheet.getColorModel().hasAlpha(), stem);
            for (var facing : ActorFacing.values()) {
                assertEquals(new ActorClipData.Point(16, 4), data.pivot(facing));
                var hashes = new java.util.HashSet<Integer>();
                for (int i = 0; i < data.clip(facing).frames().size(); i++) {
                    int[] px = sheet.getRGB(i * 32, facing.row() * 32, 32, 32, null, 0, 32);
                    assertTrue(java.util.Arrays.stream(px).anyMatch(p -> (p >>> 24) == 0));
                    assertTrue(java.util.Arrays.stream(px).anyMatch(p -> (p >>> 24) > 0));
                    hashes.add(java.util.Arrays.hashCode(px));
                    for (String anchor : art.anchors) {
                        var w = data.anchor(ActorFacing.WEST, i, anchor);
                        var e = data.anchor(ActorFacing.EAST, i, anchor);
                        assertEquals(new ActorClipData.Point(32 - w.x(), w.y()), e);
                    }
                }
                assertEquals(data.clip(facing).frames().size(), hashes.size(), stem + " " + facing);
            }
            return data;
        }
    }
}

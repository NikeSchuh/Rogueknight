package io.github.nikeschuh.rogueknight.animation;

import com.badlogic.gdx.Input;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;

import static io.github.nikeschuh.rogueknight.animation.ActorFacing.*;
import static org.junit.jupiter.api.Assertions.*;

final class RowanSlashTest {
    private static final String STEM = "/sprites/actors/rowan-attack-slash";

    private record Sheet(BufferedImage image, String metadata, ActorClipData data) {}

    private Sheet load() throws IOException {
        try (var png = getClass().getResourceAsStream(STEM + ".png");
             var json = getClass().getResourceAsStream(STEM + ".json")) {
            assertNotNull(png);
            assertNotNull(json);
            var image = ImageIO.read(png);
            var metadata = new String(json.readAllBytes(), StandardCharsets.UTF_8);
            return new Sheet(image, metadata, ActorClipData.parseSlash(STEM, metadata, image.getWidth(), image.getHeight()));
        }
    }

    @Test
    void packagedSheetHasThreeDistinctPosesAndVisibleHandAndContactAnchors() throws IOException {
        var sheet = load();
        assertEquals(96, sheet.image().getWidth());
        assertEquals(96, sheet.image().getHeight());
        assertTrue(sheet.image().getColorModel().hasAlpha());
        for (var facing : ActorFacing.values()) {
            var data = sheet.data();
            var frames = data.clip(facing).frames();
            assertEquals(new ActorClipData.Point(16, 4), data.pivot(facing));
            assertFalse(data.clip(facing).looping());
            assertEquals(3, frames.size());
            var unique = new HashSet<Integer>();
            for (int i = 0; i < frames.size(); i++) {
                int[] pixels = sheet.image().getRGB(data.column(facing, i) * 32, facing.row() * 32, 32, 32, null, 0, 32);
                assertTrue(unique.add(Arrays.hashCode(pixels)));
                assertEquals(i == 1 ? SwordSwing.CONTACT_EVENT : null, frames.get(i).event());
                assertTrue(opaqueNear(pixels, data.anchor(facing, i, "weapon"), facing.mirrored()));
            }
            assertTrue(opaqueNear(sheet.image().getRGB(data.column(facing, 1) * 32, facing.row() * 32,
                32, 32, null, 0, 32), data.anchor(facing, 1, "bladeContact"), facing.mirrored()));
        }
    }

    private boolean opaqueNear(int[] pixels, ActorClipData.Point anchor, boolean mirror) {
        int x = mirror ? 32 - anchor.x() : anchor.x();
        int y = 32 - anchor.y();
        for (int py = Math.max(0, y - 1); py <= Math.min(31, y + 1); py++) {
            for (int px = Math.max(0, x - 1); px <= Math.min(31, x + 1); px++) {
                if ((pixels[py * 32 + px] >>> 24) == 255) return true;
            }
        }
        return false;
    }

    @Test
    void oneShotContactsOnlyOnCutAndLocksFacingUntilRecoveryEnds() throws IOException {
        var data = load().data();
        var swing = new SwordSwing(data);
        assertTrue(swing.start(EAST));
        assertEquals(0, swing.frameIndex());
        for (int i = 0; i < 10; i++) assertTrue(swing.step().isEmpty());
        assertEquals(0, swing.frameIndex());
        assertFalse(swing.start(NORTH));
        var contact = swing.step().orElseThrow();
        assertEquals(1, swing.frameIndex());
        assertEquals(EAST, contact.facing());
        assertEquals(32, data.anchor(WEST, 1, "weapon").x() + contact.hand().x());
        assertEquals(32, data.anchor(WEST, 1, "bladeContact").x() + contact.blade().x());
        for (int i = 0; i < 6; i++) assertTrue(swing.step().isEmpty());
        assertEquals(2, swing.frameIndex());
        for (int i = 0; i < 11; i++) assertTrue(swing.step().isEmpty());
        assertFalse(swing.active());
        assertTrue(swing.start(NORTH));
        swing.cancel();
        for (int i = 0; i < 30; i++) assertTrue(swing.step().isEmpty());
    }

    @Test
    void aHeldAttackInputStartsOnlyOneSwingEvenWithCatchUpAndNoDrawing() throws IOException {
        var swing = new SwordSwing(load().data());
        var input = new ActionInput();
        var hits = new ArrayList<SwordSwing.Contact>();
        var simulation = new PlaySimulation(null, 0, 0, (direction, moved) -> {
            swing.step(SOUTH).ifPresent(hits::add);
        });
        input.keyDown(Input.Keys.J);
        assertTrue(input.takePress(Action.ATTACK) && swing.queue());
        simulation.advance(8_000_000, 0, 0); // First render has no fixed tick.
        input.clearPresses();               // The game's end-of-render cleanup.
        assertFalse(swing.active());
        for (int i = 0; i < 20; i++) {
            input.keyDown(Input.Keys.J);
            if (input.takePress(Action.ATTACK)) swing.queue();
            simulation.advance(85_000_000, 0, 0);
        }
        assertEquals(1, hits.size());
        assertFalse(swing.active());
    }

    @Test
    void rejectsWrongContactEventOrMissingAnchor() throws IOException {
        var meta = load().metadata();
        assertThrows(IllegalArgumentException.class, () -> ActorClipData.parseSlash(STEM,
            meta.replace("blade-contact", "early"), 96, 96));
        assertThrows(IllegalArgumentException.class, () -> ActorClipData.parseSlash(STEM,
            meta.replace("bladeContact", "tip"), 96, 96));
    }
}

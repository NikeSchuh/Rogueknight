package io.github.nikeschuh.rogueknight.audio;

import io.github.nikeschuh.rogueknight.animation.ActorClipData.Point;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.Clip;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.TickEvents;
import io.github.nikeschuh.rogueknight.animation.SwordSwing.Contact;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Payment;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CombatSoundTest {
    @Test
    void swordOnlySoundsAtContactAndRejectedDodgeIsSilent() {
        var contact = new Contact(ActorFacing.WEST, new Point(2, 4), new Point(3, 5));
        assertEquals(List.of(), CombatSound.action(new TickEvents(Clip.SLASH, null, null)));
        assertEquals(List.of(CombatSound.SWORD), CombatSound.action(new TickEvents(null, contact, null)));
        assertEquals(List.of(CombatSound.DODGE), CombatSound.action(new TickEvents(Clip.DODGE, null, null)));
        assertEquals(List.of(), CombatSound.action(new TickEvents(null, null, Payment.NOT_ENOUGH_STAMINA)));
    }

    @Test
    void hurtAndImpactRequirePositiveDamageAndHaveDistinctRouting() {
        assertTrue(CombatSound.hit(new Hit(1, Channel.PHYSICAL, 0), true).isEmpty());
        assertEquals(CombatSound.HURT, CombatSound.hit(new Hit(1, Channel.PHYSICAL, 5), true).orElseThrow());
        assertEquals(CombatSound.IMPACT, CombatSound.hit(new Hit(2, Channel.PHYSICAL, 5), false).orElseThrow());
    }

    @Test
    void bundledEffectsAreFourDistinctMonoPcmCuesAndMatchTheirDurations() throws Exception {
        var digests = new HashSet<String>();
        for (var cue : CombatSound.values()) {
            var stream = getClass().getClassLoader().getResourceAsStream(cue.file());
            assertNotNull(stream);
            try (var signal = AudioSystem.getAudioInputStream(new BufferedInputStream(stream))) {
                assertEquals(44100f, signal.getFormat().getSampleRate());
                assertEquals(1, signal.getFormat().getChannels());
                assertEquals(16, signal.getFormat().getSampleSizeInBits());
                assertEquals(cue.durationMillis() * 441L / 10, signal.getFrameLength());
                byte[] raw = signal.readAllBytes();
                assertTrue(digests.add(java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(raw))));
            }
        }
    }
}

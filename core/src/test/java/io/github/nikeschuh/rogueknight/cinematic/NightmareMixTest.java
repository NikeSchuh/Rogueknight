package io.github.nikeschuh.rogueknight.cinematic;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class NightmareMixTest {
    private static final String DIR = "cinematics/nightmare/";
    private static final int RATE = 22_050;

    @Test void onlyTheBreathAndTwoTollsAreDispatchedAtTheirAuthoredTicks() throws Exception {
        var scene = timeline();
        var player = new CutscenePlayer(scene);
        var heard = new ArrayList<CutsceneTimeline.AudioCue>();
        player.advance(57, heard::add);
        assertTrue(heard.isEmpty());
        player.advance(1, heard::add);
        assertEquals(1, heard.size());
        player.setPaused(true);
        player.advance(700, heard::add);
        assertEquals(58, player.tick());
        assertEquals(1, heard.size());
        player.setPaused(false);
        player.advance(416, heard::add);
        assertEquals(List.of(58, 326, 474), heard.stream().map(CutsceneTimeline.AudioCue::tick).toList());
        assertEquals(List.of(DIR + "dream-breath-reversed.wav", DIR + "dream-bell-first.wav",
            DIR + "dream-bell-cut.wav"), heard.stream().map(CutsceneTimeline.AudioCue::asset).toList());
        player.advance(186, heard::add);
        assertTrue(player.finished());
        assertEquals(3, heard.size(), "No further audio begins before or after waking");

        var skipped = new CutscenePlayer(scene);
        skipped.advance(58, cue -> {});
        skipped.skip();
        skipped.advance(660, ignored -> fail("Skip must not emit discarded tolls"));
    }

    @Test void decodedAssetsRiseIntoOfferRingDistinctlyAndCutToSilenceBeforeWake() throws Exception {
        var scene = timeline();
        var breathCue = scene.audio().get(0);
        var firstCue = scene.audio().get(1);
        var cutCue = scene.audio().get(2);
        var breath = pcm(breathCue.asset());
        var first = pcm(firstCue.asset());
        var cut = pcm(cutCue.asset());

        assertTrue(rms(breath, .80, .93) > 15 * rms(breath, .05, .18), "Reverse breath should build");
        assertTrue(rms(first, .02, .12) * firstCue.gain() > 2 * rms(breath, .80, .93) * breathCue.gain(),
            "First bell strike should read above the earlier breath");
        assertTrue(rms(cut, .02, .12) * cutCue.gain() > rms(first, .02, .12) * firstCue.gain(),
            "Second bell is slightly closer");
        assertTrue(rms(first, 1.50, 1.61) < rms(first, .1, .2) / 12,
            "First ring should fall away on its own");
        assertTrue(rms(cut, 1.09, 1.14) > .02, "Second bell should still ring just before the cut");
        assertEquals(0, cut[cut.length - 1], "Short zeroed edge prevents a click");

        assertTrue(endTick(breathCue, breath) <= 120, "Silent on the offer cut");
        assertTrue(endTick(firstCue, first) < cutCue.tick(), "No masking overlap between strikes");
        assertTrue(scene.storyCue().tick() - endTick(cutCue, cut) >= 3, "Silent edit before Rowan wakes");
        assertTrue(peak(breath) * breathCue.gain() < .25);
        assertTrue(peak(first) * firstCue.gain() < .65);
        assertTrue(peak(cut) * cutCue.gain() < .65);
    }

    private static CutsceneTimeline timeline() throws Exception {
        try (var source = NightmareMixTest.class.getResourceAsStream("/cinematics/nightmare.json")) {
            assertNotNull(source);
            return CutsceneLoader.read(new InputStreamReader(source, StandardCharsets.UTF_8), "nightmare.json");
        }
    }

    private static short[] pcm(String asset) throws Exception {
        var url = NightmareMixTest.class.getResource("/" + asset);
        assertNotNull(url, asset);
        try (var audio = AudioSystem.getAudioInputStream(url)) {
            var format = audio.getFormat();
            assertEquals(AudioFormat.Encoding.PCM_SIGNED, format.getEncoding());
            assertEquals((float) RATE, format.getFrameRate());
            assertEquals(1, format.getChannels());
            assertEquals(16, format.getSampleSizeInBits());
            assertFalse(format.isBigEndian());
            var bytes = audio.readAllBytes();
            assertEquals(Math.toIntExact(audio.getFrameLength()) * Short.BYTES, bytes.length);
            var samples = new short[bytes.length / Short.BYTES];
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
            return samples;
        }
    }

    private static double endTick(CutsceneTimeline.AudioCue cue, short[] samples) {
        return cue.tick() + (double) samples.length * CutsceneTimeline.TICKS_PER_SECOND / RATE;
    }

    private static double peak(short[] samples) {
        int max = 0;
        for (short sample : samples) max = Math.max(max, Math.abs((int) sample));
        return max / 32768.0;
    }

    private static double rms(short[] samples, double from, double until) {
        int start = (int) (from * RATE);
        int end = (int) (until * RATE);
        double squares = 0;
        for (int i = start; i < end; i++) {
            double sample = samples[i] / 32768.0;
            squares += sample * sample;
        }
        return Math.sqrt(squares / (end - start));
    }
}

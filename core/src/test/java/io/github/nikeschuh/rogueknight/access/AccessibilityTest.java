package io.github.nikeschuh.rogueknight.access;

import com.badlogic.gdx.Preferences;
import io.github.nikeschuh.rogueknight.access.AccessOptions.Option;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccessibilityTest {
    @Test
    void settingsRoundTripInOneInstallationWithoutCrossingIntoAnother() {
        Path first = Path.of("copy-A/lib/rogueknight.jar");
        String a = InstallationProfile.preferenceName(first);
        assertEquals(a, InstallationProfile.preferenceName(Path.of("copy-A/lib/rogueknight-next.jar")));
        assertNotEquals(a, InstallationProfile.preferenceName(Path.of("copy-B/lib/rogueknight.jar")));
        var local = new HashMap<String, Integer>();
        var prefs = (Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
            new Class<?>[]{Preferences.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getInteger" -> local.getOrDefault((String) args[0], (Integer) args[1]);
                case "putInteger" -> { local.put((String) args[0], (Integer) args[1]); yield proxy; }
                case "flush" -> null;
                default -> throw new UnsupportedOperationException();
            });
        var options = new AccessOptions(prefs);
        assertTrue(options.atmosphericFog());
        assertTrue(options.fullWorldEffects());
        options.adjust(Option.WORLD_EFFECTS, -1);
        options.adjust(Option.ATMOSPHERIC_FOG, 1);
        options.adjust(Option.TEXT_SCALE, 2);
        options.adjust(Option.TEXT_SPEED, -1);
        options.adjust(Option.REDUCED_FLASHES, 1);
        options.adjust(Option.SHAKE, 2);
        options.adjust(Option.SOUND_CUES, 1);
        var reloaded = new AccessOptions(prefs);
        assertEquals(1.25f, reloaded.textScale());
        assertEquals(18, reloaded.charsPerSecond());
        assertTrue(reloaded.reducedFlashes());
        assertEquals(0f, reloaded.cameraShake());
        assertTrue(reloaded.soundCues());
        assertFalse(reloaded.atmosphericFog());
        assertFalse(reloaded.fullWorldEffects());
        reloaded.adjust(Option.WORLD_EFFECTS, 1);
        assertTrue(new AccessOptions(prefs).fullWorldEffects());
        reloaded.adjust(Option.ATMOSPHERIC_FOG, 1);
        assertTrue(new AccessOptions(prefs).atmosphericFog());
    }

    @Test
    void textRevealAndShakeAreBoundedAndSettingsCanRemoveTheirMotion() {
        assertEquals("A✨", TextReveal.at("A✨B", .8, 3));
        assertEquals("A✨B", TextReveal.at("A✨B", 0, 0));
        var shake = new CameraShake();
        shake.kick(50);
        assertEquals(new CameraShake.Offset(0, 0), shake.offset(50, 0));
        assertEquals(5, shake.offset(50, 1).x());
        assertEquals(new CameraShake.Offset(0, 0), shake.offset(61, 1));
    }

    @Test
    void urgentVisualCueShowsDirectionAndIsNotReplacedByABusyMeleeEvent() {
        var events = new SoundCaption();
        events.show(SoundCaption.Cue.BOSS, -32, 10);
        events.show(SoundCaption.Cue.IMPACT, 0, 11);
        assertEquals("[Boss attack warning (left)]", events.read(11));
        assertNull(events.read(100));
        events.show(SoundCaption.Cue.HURT, 0, 101);
        assertEquals("[Rowan hurt]", events.read(101));
    }
}

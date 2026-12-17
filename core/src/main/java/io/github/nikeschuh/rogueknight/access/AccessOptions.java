package io.github.nikeschuh.rogueknight.access;

import com.badlogic.gdx.Preferences;

public final class AccessOptions {
    public enum Option {
        TEXT_SCALE("Text scale", "access-text-scale", 1, new int[]{90, 100, 110, 125}, null),
        TEXT_SPEED("Text speed", "access-text-speed", 1, new int[]{18, 50, 90, 0}, new String[]{"Slow", "Normal", "Fast", "Instant"}),
        REDUCED_FLASHES("Reduced flashes", "access-reduced-flashes", 0, new int[]{0, 1}, new String[]{"Off", "On"}),
        SHAKE("Camera shake", "access-camera-shake", 2, new int[]{0, 25, 50, 100}, null),
        SOUND_CUES("Visual sound cues", "access-sound-cues", 0, new int[]{0, 1}, new String[]{"Off", "On"}),
        ATMOSPHERIC_FOG("Atmospheric fog", "access-atmospheric-fog", 1, new int[]{0, 1}, new String[]{"Off", "On"}),
        WORLD_EFFECTS("World effects", "access-world-effects", 1, new int[]{0, 1}, new String[]{"Low", "Full"});

        public final String label;
        final String key;
        final int fallback;
        final int[] values;
        final String[] names;
        Option(String label, String key, int fallback, int[] values, String[] names) {
            this.label = label; this.key = key; this.fallback = fallback; this.values = values; this.names = names;
        }
    }

    private final Preferences preferences;
    private final int[] indexes = new int[Option.values().length];

    public AccessOptions(Preferences preferences) {
        this.preferences = preferences;
        for (var option : Option.values()) {
            int stored = preferences.getInteger(option.key, option.values[option.fallback]);
            indexes[option.ordinal()] = option.fallback;
            for (int i = 0; i < option.values.length; i++) {
                if (option.values[i] == stored) indexes[option.ordinal()] = i;
            }
        }
    }

    public void adjust(Option option, int direction) {
        int idx = option.ordinal();
        indexes[idx] = Math.floorMod(indexes[idx] + direction, option.values.length);
        preferences.putInteger(option.key, value(option));
        preferences.flush();
    }

    public int value(Option option) { return option.values[indexes[option.ordinal()]]; }
    public String label(Option option) {
        return option.names == null ? value(option) + "%" : option.names[indexes[option.ordinal()]];
    }
    public static float maximumTextScale() {
        return java.util.Arrays.stream(Option.TEXT_SCALE.values).max().orElseThrow() / 100f;
    }

    public float textScale() { return value(Option.TEXT_SCALE) / 100f; }
    public int charsPerSecond() { return value(Option.TEXT_SPEED); }
    public float cameraShake() { return value(Option.SHAKE) / 100f; }
    public boolean reducedFlashes() { return value(Option.REDUCED_FLASHES) != 0; }
    public boolean fullWorldEffects() { return value(Option.WORLD_EFFECTS) != 0; }
    public boolean atmosphericFog() { return value(Option.ATMOSPHERIC_FOG) != 0; }
    public boolean soundCues() { return value(Option.SOUND_CUES) != 0; }
}

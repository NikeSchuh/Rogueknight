package io.github.nikeschuh.rogueknight.audio;

import com.badlogic.gdx.Preferences;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;

/** A settings transaction: the mixer previews changes; only Apply writes preferences. */
public final class VolumeOptions {
    public enum Channel {
        MASTER("Master", null), MUSIC("Music", Bus.MUSIC), AMBIENCE("Ambience", Bus.AMBIENCE),
        INTERFACE("Interface", Bus.INTERFACE), COMBAT("Combat", Bus.COMBAT);
        public final String label;
        public final Bus bus;
        Channel(String label, Bus bus) { this.label = label; this.bus = bus; }
        String key() { return "volume-" + name().toLowerCase(java.util.Locale.ROOT); }
        public Bus previewBus() { return bus == null ? Bus.COMBAT : bus; }
        float gain(AudioBuses audio) { return bus == null ? audio.masterGain() : audio.mix(bus).gain(); }
        void setGain(AudioBuses audio, int value) {
            if (bus == null) audio.setMasterGain(value / 100f);
            else audio.setGain(bus, value / 100f);
        }
    }

    private final AudioBuses audio;
    private final Preferences preferences;
    private int[] previous;
    private int selected;

    public VolumeOptions(AudioBuses audio, Preferences preferences) {
        this.audio = audio;
        this.preferences = preferences;
        for (var channel : Channel.values()) channel.setGain(audio, clamp(preferences.getInteger(channel.key(), 100)));
    }

    private static int clamp(int value) { return Math.max(0, Math.min(100, value)); }
    public boolean open() { return previous != null; }
    public int value(Channel channel) { return Math.round(channel.gain(audio) * 100); }
    public int selected() { return selected; }
    public int rows() { return Channel.values().length + 2; }
    public void select(int row) { selected = row; }
    public void move(int direction) { selected = Math.floorMod(selected + direction, rows()); }

    public void begin() {
        if (open()) return;
        previous = new int[Channel.values().length];
        for (var channel : Channel.values()) previous[channel.ordinal()] = value(channel);
        selected = 0;
    }

    public boolean preview(Channel channel, int value) {
        if (!open()) return false;
        int target = clamp(value);
        if (target == value(channel)) return false;
        channel.setGain(audio, target);
        return true;
    }

    public void apply() {
        if (!open()) return;
        for (var channel : Channel.values()) preferences.putInteger(channel.key(), value(channel));
        preferences.flush();
        previous = null;
    }

    public void cancel() {
        if (!open()) return;
        for (var channel : Channel.values()) channel.setGain(audio, previous[channel.ordinal()]);
        previous = null;
    }
}

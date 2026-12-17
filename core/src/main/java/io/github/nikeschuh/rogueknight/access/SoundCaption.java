package io.github.nikeschuh.rogueknight.access;

public final class SoundCaption {
    public enum Cue {
        SWING("Sword swing", 1), IMPACT("Hit landed", 2), DODGE("Dodge", 1), HURT("Rowan hurt", 3),
        BOSS("Boss attack warning", 4);
        final String label;
        final int priority;
        Cue(String label, int priority) { this.label = label; this.priority = priority; }
    }

    private Cue cue;
    private String direction = "";
    private long until;

    public void show(Cue next, double offsetX, long tick) {
        if (cue != null && until > tick && cue.priority > next.priority) return;
        cue = next;
        direction = next == Cue.BOSS && Math.abs(offsetX) > 12 ? (offsetX < 0 ? " (left)" : " (right)") : "";
        until = tick + 90;
    }

    public String read(long tick) { return cue == null || tick >= until ? null : "[" + cue.label + direction + "]"; }
    public void clear() { cue = null; }
}

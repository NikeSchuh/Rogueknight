package io.github.nikeschuh.rogueknight.world;

import java.util.Comparator;

/** Painter order for a y-up world: north is behind south. */
public final class SceneDepth {
    public static final float FADED_ALPHA = 0.30f;
    public record Bounds(float x, float y, float width, float height) {
        boolean overlaps(Bounds other) {
            return x < other.x + other.width && x + width > other.x
                && y < other.y + other.height && y + height > other.y;
        }
    }
    public record Anchor(String id, float footY, boolean actor) {}

    public static final Comparator<Anchor> BACK_TO_FRONT = Comparator
        .comparingDouble(Anchor::footY).reversed()
        .thenComparing(Anchor::actor)
        .thenComparing(Anchor::id);

    private SceneDepth() {}

    public static float targetAlpha(Anchor prop, Bounds propPixels, boolean fades, Anchor actor, Bounds actorPixels) {
        return fades && BACK_TO_FRONT.compare(actor, prop) < 0 && propPixels.overlaps(actorPixels) ? FADED_ALPHA : 1f;
    }

    /** Move to target over roughly one eighth of a second, independent of frame rate. */
    public static float fade(float current, float target, float deltaSeconds) {
        float step = Math.max(0, deltaSeconds) * 5.6f;
        return current < target ? Math.min(target, current + step) : Math.max(target, current - step);
    }
}

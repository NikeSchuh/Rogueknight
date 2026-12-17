package io.github.nikeschuh.rogueknight.audio;

import io.github.nikeschuh.rogueknight.animation.RowanAnimator.Clip;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.TickEvents;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;

import java.util.List;
import java.util.Optional;

/** Each cue maps to authoritative events, never to rendering or raw input. */
public enum CombatSound {
    SWORD("sword", 190, 6), IMPACT("impact", 160, 6), DODGE("dodge", 230, 8), HURT("hurt", 250, 8);

    private final String file;
    private final int durationMillis;
    private final int repeatTicks;

    CombatSound(String stem, int durationMillis, int repeatTicks) {
        this.file = "audio/combat/" + stem + ".wav";
        this.durationMillis = durationMillis;
        this.repeatTicks = repeatTicks;
    }

    public String file() { return file; }
    public int durationMillis() { return durationMillis; }
    public int durationTicks() { return (durationMillis * 60 + 999) / 1000; }
    public int repeatTicks() { return repeatTicks; }

    public static List<CombatSound> action(TickEvents tick) {
        if (tick.started() == Clip.DODGE) return tick.contact() == null ? List.of(DODGE) : List.of(DODGE, SWORD);
        return tick.contact() == null ? List.of() : List.of(SWORD);
    }

    public static Optional<CombatSound> hit(Hit hit, boolean playerTarget) {
        if (hit.healthLost() <= 0) return Optional.empty();
        return Optional.of(playerTarget ? HURT : IMPACT);
    }
}

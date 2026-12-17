package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.story.MorningRoutine;

import java.util.Optional;

/** Real prologue scene. Never guess Elin's clue when the save has no valid morning choice. */
public final class Abduction {
    public static final int THIRD_TOLL_TICK = 360;

    public enum Prop {
        HANDBELL("handbell", "bell-mark"),
        CHALK("chalk", "chalk-arrow");

        private final String assetStem;
        private final String outcome;

        Prop(String assetStem, String outcome) {
            this.assetStem = assetStem;
            this.outcome = outcome;
        }

        public String resource() { return "cinematics/abduction-" + assetStem + ".json"; }
        public String markAsset() { return "cinematics/abduction/" + assetStem + "-mark.png"; }
        public String outcomeId() { return "rogueknight:flag/elin-left-" + outcome; }
    }

    private Abduction() {}

    public static Optional<Prop> forRun(RunProgress run) {
        if (!run.flag(MorningRoutine.EXCHANGE_FINISHED)
            || !MorningRoutine.DOOR.equals(MorningRoutine.entry(MorningRoutine.DOOR, run))) return Optional.empty();
        return run.outcomes().selected(MorningRoutine.KIT).flatMap(choice -> {
            if (MorningRoutine.HAND_BELL.equals(choice)) return Optional.of(Prop.HANDBELL);
            if (MorningRoutine.CHALK.equals(choice)) return Optional.of(Prop.CHALK);
            return Optional.empty();
        });
    }
}

package io.github.nikeschuh.rogueknight.simulation.replay;

import io.github.nikeschuh.rogueknight.combat.AttackTimeline;
import io.github.nikeschuh.rogueknight.simulation.FixedStepClock;
import io.github.nikeschuh.rogueknight.simulation.LootTable;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.simulation.RunRandom;

import java.util.ArrayList;
import java.util.List;

/** Headless test scenario built from the same movement, attack timing, and RNG primitives as the game. */
public final class ReplaySession {
    private static final LootTable<String> TEST_DROPS = new LootTable<>(List.of(
        new LootTable.Entry<>("nothing", 5), new LootTable.Entry<>("iron", 3), new LootTable.Entry<>("amber", 2)));

    public record Result(double x, double y, long ticks, int attackStarts, int strikes, int lootRolls,
                         List<String> outcomes) {
        public Result {
            outcomes = List.copyOf(outcomes);
        }
    }

    private final long seed;
    private final RunRandom random;
    private final PlaySimulation play = new PlaySimulation();
    private final List<ReplayTape.Input> captured = new ArrayList<>();
    private final List<String> outcomes = new ArrayList<>();
    private AttackTimeline attack;
    private int millisecondsRemainder;
    private int attackStarts;
    private int strikes;

    public ReplaySession(long seed) {
        this.seed = seed;
        random = new RunRandom(seed);
    }

    public void recordTick(ReplayTape.Input input) {
        step(input);
        captured.add(input);
    }

    public ReplayTape tape() {
        return new ReplayTape(seed, captured);
    }

    public Result result() {
        return new Result(play.x(), play.y(), play.ticks(), attackStarts, strikes, outcomes.size(), outcomes);
    }

    public static Result replay(ReplayTape tape) {
        var session = new ReplaySession(tape.seed());
        for (var input : tape.inputs()) session.step(input);
        return session.result();
    }

    private void step(ReplayTape.Input input) {
        play.step(input.x(), input.y());
        if (input.attackPressed() && attack == null) {
            attack = new AttackTimeline(80 + 20 * random.nextEncounterIndex(3), 35, 85);
            attackStarts++;
        }

        // Convert 1/60 s ticks to the attack timeline's integer milliseconds without drift.
        millisecondsRemainder += 1000;
        int elapsedMs = millisecondsRemainder / FixedStepClock.TICKS_PER_SECOND;
        millisecondsRemainder %= FixedStepClock.TICKS_PER_SECOND;
        if (attack != null) {
            if (attack.advance(elapsedMs)) {
                strikes++;
                outcomes.add(TEST_DROPS.roll(random));
            }
            if (attack.phase() == AttackTimeline.Phase.COMPLETE) attack = null;
        }
    }
}

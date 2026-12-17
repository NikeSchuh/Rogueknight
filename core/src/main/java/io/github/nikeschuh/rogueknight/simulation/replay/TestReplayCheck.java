package io.github.nikeschuh.rogueknight.simulation.replay;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TestReplayCheck {
    private TestReplayCheck() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected a replay output file");
        var output = Path.of(args[0]).toAbsolutePath();
        Files.createDirectories(output.getParent());
        var live = recordSample(0x524F4755454B4E49L);
        Files.writeString(output, live.tape().toJson());

        var replay = ReplaySession.replay(ReplayTape.fromJson(Files.readString(output)));
        if (!live.result().equals(replay)) {
            throw new IllegalStateException("Replay diverged: recorded " + live.result() + ", replayed " + replay);
        }
        System.out.printf(java.util.Locale.ROOT,
            "Replay matched: seed=%d, ticks=%d, final=(%.2f, %.2f), attacks=%d, strikes=%d, loot rolls=%d%n",
            live.tape().seed(), replay.ticks(), replay.x(), replay.y(), replay.attackStarts(), replay.strikes(), replay.lootRolls());
    }

    static ReplaySession recordSample(long seed) {
        var live = new ReplaySession(seed);
        for (int tick = 0; tick < 60; tick++) {
            int x = tick < 20 ? 1 : tick >= 40 && tick < 50 ? -1 : 0;
            int y = tick >= 20 && tick < 40 ? 1 : 0;
            live.recordTick(new ReplayTape.Input(x, y, tick % 20 == 0));
        }
        return live;
    }
}

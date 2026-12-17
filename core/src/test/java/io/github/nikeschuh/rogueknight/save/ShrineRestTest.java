package io.github.nikeschuh.rogueknight.save;

import io.github.nikeschuh.rogueknight.content.ContentId;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShrineRestTest {
    @Test
    void stagingPreservesTheCurrentCheckpointAndProgressUntilCommit() throws Exception {
        var before = SaveCodec.decode(Files.readString(Path.of("src/test/resources/saves/minimal-v1.json")));
        var progress = new RunProgress(before);
        var actor = before.player();
        var checkpoint = new SaveSnapshot.Shrine(actor.roomId(), new ContentId("rogueknight:shrine/courtyard-shrine"));
        var rested = new SaveSnapshot.Player(actor.roomId(), actor.x(), actor.y(), actor.facing(),
            actor.baseAttributes(), 100, actor.focus(), actor.stamina(), 3);
        var staged = progress.snapshotAtShrine(rested, 25, checkpoint);
        assertEquals(before.shrine(), progress.snapshot(actor, 25).shrine());
        assertEquals(checkpoint, staged.shrine());
        assertEquals(rested, SaveCodec.decode(SaveCodec.encode(staged)).player());
        assertEquals(before.equipment(), staged.equipment());
        assertEquals(before.worldFlags(), staged.worldFlags());
        assertEquals(before.discoveredFacts(), staged.discoveredFacts());
        assertEquals(before.exploration(), staged.exploration());
        progress.activateShrine(checkpoint);
        assertEquals(checkpoint, progress.snapshot(rested, 25).shrine());
    }
    @Test
    void progressEarnedAfterACheckpointRemainsInTheLiveRunAndNextSnapshot() throws Exception {
        var before = SaveCodec.decode(Files.readString(Path.of("src/test/resources/saves/minimal-v1.json")));
        var progress = new RunProgress(before);
        var tell = new ContentId("rogueknight:fact/second-tell");
        var choice = new ContentId("rogueknight:flag/committed-choice");
        var boss = new ContentId("rogueknight:flag/boss-cleared");
        var reward = new ContentId("rogueknight:flag/spent-reward");
        progress.discover(tell);
        assertTrue(progress.claimFlag(choice));
        assertTrue(progress.claimFlag(reward));
        progress.setFlag(boss);
        assertEquals(before.shrine(), progress.shrine());
        var next = new RunProgress(SaveCodec.decode(SaveCodec.encode(progress.snapshot(before.player(), 180))));
        assertTrue(next.snapshot(before.player(), 0).discoveredFacts().contains(tell));
        assertTrue(next.flag(boss));
        assertFalse(next.claimFlag(choice));
        assertFalse(next.claimFlag(reward));
    }
}

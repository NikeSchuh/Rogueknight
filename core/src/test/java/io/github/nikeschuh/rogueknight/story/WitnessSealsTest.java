package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WitnessSealsTest {
    private static ContentId id(String local) { return new ContentId("rogueknight:" + local); }

    private final SaveSnapshot fresh = SaveSlots.newRun(97, RoomTravel.ENTRY, 224, 64);
    private final WitnessSeals seals = WitnessSeals.CAMPAIGN;
    private static final ContentId BRAZIER = id("choice/ashwick-brazier");
    private static final ContentId TEND = id("choice/ashwick-brazier/tend");
    private static final ContentId BANK = id("choice/ashwick-brazier/bank");

    @Test
    void firstCommitmentEarnsExactlyOneSealAndCanBackfillOldSaves() {
        var old = new RunProgress(fresh);
        old.commitChoice(BRAZIER, TEND);
        var run = reload(old);
        assertEquals(0, seals.endingEvidence(run).size());
        assertEquals(List.of(WitnessSeals.ASHWICK), seals.awardForCommitments(run).stream().map(WitnessSeals.Rule::region).toList());
        assertEquals(Set.of(WitnessSeals.ASHWICK), seals.endingEvidence(run));
        assertEquals(fresh.equipment(), run.equipment());
        assertTrue(run.autosave().pending());
        run = reload(run);
        assertTrue(seals.awardForCommitments(run).isEmpty());
        assertFalse(seals.recover(run, WitnessSeals.ASHWICK, RoomTravel.COURTYARD));
        assertEquals(1, seals.endingEvidence(run).size());
        assertFalse(run.autosave().pending());
    }

    @Test
    void alternateNeedsTheLocalActWithoutChangingTheCommittedChoice() {
        var run = new RunProgress(fresh);
        assertFalse(seals.recover(run, WitnessSeals.ASHWICK, RoomTravel.COURTYARD));
        assertTrue(run.commitChoice(BRAZIER, BANK));
        assertTrue(seals.awardForCommitments(run).isEmpty());
        assertTrue(seals.endingEvidence(run).isEmpty());
        assertFalse(seals.recover(run, WitnessSeals.ASHWICK, RoomTravel.ENTRY));
        assertTrue(seals.recover(run, WitnessSeals.ASHWICK, RoomTravel.COURTYARD));
        assertFalse(seals.recover(run, WitnessSeals.ASHWICK, RoomTravel.COURTYARD));
        assertEquals(BANK, run.outcomes().selected(BRAZIER).orElseThrow());
        var loaded = reload(run);
        assertEquals(Set.of(WitnessSeals.ASHWICK), seals.endingEvidence(loaded));
        assertFalse(seals.recover(loaded, WitnessSeals.ASHWICK, RoomTravel.COURTYARD));
        assertFalse(loaded.outcomes().test(TEND));
        assertFalse(loaded.autosave().pending());
    }

    @Test
    void endingCountsDistinctConfiguredRegions() {
        var ashwick = seals.rule(WitnessSeals.ASHWICK).orElseThrow();
        var fen = new WitnessSeals.Rule(id("region/fen"), "Fen", id("choice/ferry/help"), id("choice/ferry/pass"),
            id("room/fen"));
        var registry = new WitnessSeals(List.of(ashwick, fen));
        assertThrows(IllegalArgumentException.class, () -> new WitnessSeals(List.of(ashwick, ashwick)));
        var run = new RunProgress(fresh);
        run.commitChoice(BRAZIER, TEND);
        run.commitChoice(id("choice/ferry"), id("choice/ferry/pass"));
        registry.awardForCommitments(run);
        assertTrue(registry.recover(run, fen.region(), fen.recoveryRoom()));
        assertEquals(Set.of(ashwick.region(), fen.region()), registry.endingEvidence(reload(run)));
    }

    private RunProgress reload(RunProgress run) {
        return new RunProgress(SaveCodec.decode(SaveCodec.encode(run.snapshot(fresh.player(), 10))));
    }
}

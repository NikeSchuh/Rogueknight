package io.github.nikeschuh.rogueknight.knowledge;

import io.github.nikeschuh.rogueknight.combat.AttackState;
import io.github.nikeschuh.rogueknight.combat.CleanDodge;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint;
import io.github.nikeschuh.rogueknight.combat.HitDetection;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.combat.SwordArc;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BestiaryCountersTest {
    private static final ContentId BELLGUARD = new ContentId("rogueknight:enemy/bellguard");
    private static final ContentId SCRIBE = new ContentId("rogueknight:enemy/fen-scribe");
    private final GroundFootprint.Wedge sweep = new GroundFootprint.Wedge(
        new SwordArc(0, 0, new SwordArc.Direction(1, 0), 34, Math.PI / 4), List.of());

    @Test
    void counterWorksBeforeSeeingOrReadingBestiaryThenSurvivesReload() {
        var fresh = SaveSlots.newRun(87, RoomTravel.ENTRY, 224, 64);
        var run = new RunProgress(fresh);
        var catalog = ContentLoader.loadBundled();
        assertTrue(FieldJournal.entries(catalog, run, ContentId::value).isEmpty());

        var resolution = new CleanDodge();
        var health = new ResourcePool(20);
        attackTick(resolution, activeSweep(), health, 18, true);
        assertEquals(20, health.current());
        assertTrue(resolution.finishSweep());
        assertTrue(BestiaryCounters.recordCleanSweepDodge(run, BELLGUARD, RoomTravel.ENTRY));
        assertFalse(BestiaryCounters.recordCleanSweepDodge(run, SCRIBE, RoomTravel.ENTRY));
        assertFalse(BestiaryCounters.recordCleanSweepDodge(run, BELLGUARD, RoomTravel.ENTRY));
        var stored = new RunProgress(SaveCodec.decode(SaveCodec.encode(run.snapshot(fresh.player(), 30))));
        var entries = FieldJournal.entries(catalog, stored, ignored -> "Ashwick Entry");
        assertEquals(1, entries.size());
        assertEquals("Bellguard", entries.get(0).title());
        assertTrue(entries.get(0).observation().contains("Dodge through"));
        assertTrue(entries.get(0).unread());
        assertEquals("Sweep dodged | Ashwick Entry", entries.get(0).sources().get(1));
    }

    @Test
    void readingEnemyDoesNotRevealTheCounterAndSuccessMakesEntryUnreadAgain() {
        var run = new RunProgress(SaveSlots.newRun(87, RoomTravel.ENTRY, 224, 64));
        var catalog = ContentLoader.loadBundled();
        run.observeEnemy(BELLGUARD, RoomTravel.ENTRY);
        run.readEntry(BELLGUARD);
        var before = FieldJournal.entries(catalog, run, ContentId::value).get(0);
        assertFalse(before.unread());
        assertFalse(before.observation().contains("Counter"));
        assertTrue(BestiaryCounters.recordCleanSweepDodge(run, BELLGUARD, RoomTravel.ENTRY));
        assertTrue(FieldJournal.entries(catalog, run, ContentId::value).get(0).unread());
    }

    @Test
    void missWhiffAndTakingDamageLaterInSameSwingDoNotCount() {
        var resolution = new CleanDodge();
        var health = new ResourcePool(20);
        assertFalse(resolution.finishSweep(), "telegraph never reached an active tick");
        attackTick(resolution, activeSweep(), health, 60, true);
        assertFalse(resolution.finishSweep(), "the sweep would not have hit");
        var swing = activeSweep();
        attackTick(resolution, swing, health, 18, true);
        swing.step();
        attackTick(resolution, swing, health, 18, false);
        assertEquals(15, health.current());
        assertFalse(resolution.finishSweep(), "invulnerability ended while the sweep could still hit");
    }

    private AttackState activeSweep() {
        var attack = new AttackState();
        attack.start(new AttackState.Timing(1, 5, 1));
        assertTrue(attack.step());
        return attack;
    }

    private void attackTick(CleanDodge result, AttackState attack, ResourcePool health, int x, boolean dodging) {
        var player = new Target(1, Faction.PLAYER, new Bounds(x - 4, -4, 8, 8), health,
            new Defense(0, Map.of()), () -> dodging);
        var hits = HitDetection.resolveGround(attack, new Attacker(2, Faction.ENEMY, CombatAttributes.ROWAN_BASE),
            new Profile(5, Map.of()), sweep, List.of(player));
        result.sample(sweep, player, hits);
    }
}

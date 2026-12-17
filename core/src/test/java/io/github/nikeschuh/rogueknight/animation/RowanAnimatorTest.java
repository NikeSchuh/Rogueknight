package io.github.nikeschuh.rogueknight.animation;

import com.badlogic.gdx.Input;
import io.github.nikeschuh.rogueknight.animation.ReactionPlayer.Kind;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.Clip;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.Pose;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.AttackState;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.combat.DamageFormula;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.HitDetection;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.simulation.WalkDirection;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.animation.RowanAnimator.Clip.*;
import static org.junit.jupiter.api.Assertions.*;

final class RowanAnimatorTest {
    private String metadata(String stem) throws IOException {
        var path = "/sprites/actors/rowan-" + stem + ".json";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private RowanAnimator animator() throws IOException {
        return animator(resources());
    }

    private CombatResources resources() {
        return new CombatResources(DerivedCombatStats.from(CombatAttributes.ROWAN_BASE));
    }

    private RowanAnimator animator(CombatResources pools) throws IOException {
        var idle = ActorClipData.parseLoop("idle", metadata("idle"), 64, 96, 2);
        var travel = ActorClipData.parseLoop("travel", metadata("travel"), 128, 96, 4);
        var slash = ActorClipData.parseSlash("slash", metadata("attack-slash"), 96, 96);
        var reactions = new EnumMap<Kind, ActorClipData>(Kind.class);
        for (var kind : Kind.values()) {
            var name = kind.name().toLowerCase(java.util.Locale.ROOT);
            reactions.put(kind, ActorClipData.parseReaction(name, metadata(name), 32 * kind.frames(), 96, kind));
        }
        return new RowanAnimator(new ActorLocomotion(idle, travel), new SwordSwing(slash), new ReactionPlayer(reactions), pools);
    }

    @Test
    void movementSelectsTravelAndStoppingKeepsTheLastFacing() throws IOException {
        var rowan = animator();
        assertEquals(new Pose(IDLE, ActorFacing.SOUTH, 0), rowan.pose());
        rowan.step(WalkDirection.NORTH_EAST, true);
        assertEquals(new Pose(TRAVEL, ActorFacing.NORTH, 0), rowan.pose());
        rowan.step(WalkDirection.IDLE, false);
        assertEquals(new Pose(IDLE, ActorFacing.NORTH, 0), rowan.pose());
        rowan.step(WalkDirection.EAST, false);
        assertEquals(new Pose(IDLE, ActorFacing.EAST, 0), rowan.pose());
    }

    @Test
    void onlyAuthoredTravelFramesPlayFootstepsAndBlockedInputDoesNotAdvanceThem() throws IOException {
        var rowan = animator();
        var footfalls = new ArrayList<Integer>();
        for (int i = 0; i < 24; i++) {
            rowan.step(WalkDirection.WEST, true);
            if (rowan.footfall()) footfalls.add(rowan.pose().index());
        }
        assertEquals(List.of(1, 3), footfalls);
        for (int i = 0; i < 60; i++) {
            rowan.step(WalkDirection.WEST, false);
            assertFalse(rowan.footfall());
        }
        rowan.request(DODGE);
        for (int i = 0; i < 10; i++) {
            rowan.step(WalkDirection.EAST, true);
            assertFalse(rowan.footfall());
        }
    }

    @Test
    void interruptionImmediatelyRestoresIdleAtTheVisibleFacingAndClearsContact() throws IOException {
        for (Clip action : new Clip[]{SLASH, DODGE, STAGGER, FALL}) {
            var rowan = animator();
            rowan.step(WalkDirection.WEST, true);
            assertTrue(rowan.request(action));
            rowan.step(WalkDirection.IDLE, false);
            assertEquals(new Pose(action, ActorFacing.WEST, 0), rowan.pose());
            rowan.step(WalkDirection.EAST, action != FALL);
            assertEquals(ActorFacing.WEST, rowan.pose().facing());
            rowan.interrupt();
            assertEquals(new Pose(IDLE, ActorFacing.WEST, 0), rowan.pose());
            for (int i = 0; i < 40; i++) {
                var events = rowan.step(WalkDirection.IDLE, false);
                assertNull(events.started());
                assertNull(events.contact());
                assertEquals(IDLE, rowan.pose().clip());
            }
        }
    }

    @Test
    void higherPriorityReactionInterruptsWindupWithoutALateContact() throws IOException {
        var rowan = animator();
        rowan.request(SLASH);
        assertEquals(SLASH, rowan.step(WalkDirection.IDLE, false).started());
        assertTrue(rowan.request(STAGGER));
        assertFalse(rowan.request(DODGE));
        assertEquals(STAGGER, rowan.step(WalkDirection.IDLE, false).started());
        for (int i = 0; i < 40; i++) assertNull(rowan.step(WalkDirection.IDLE, false).contact());
        assertEquals(IDLE, rowan.pose().clip());
    }

    @Test
    void pauseCancelsQueuedInputButDoesNotClearFall() throws IOException {
        var rowan = animator();
        rowan.request(DODGE);
        assertTrue(rowan.interruptTransient());
        assertNull(rowan.step(WalkDirection.IDLE, false).started());
        rowan.request(FALL);
        assertFalse(rowan.interruptTransient(), "pausing must preserve a queued lethal reaction");
        rowan.step(WalkDirection.IDLE, false);
        assertFalse(rowan.interruptTransient());
        assertEquals(FALL, rowan.pose().clip());
        assertFalse(rowan.finishedFall());
        for (int i = 0; i < 120; i++) rowan.step(WalkDirection.IDLE, false);
        assertTrue(rowan.finishedFall());
    }

    @Test
    void heldAttackStartsOnceEvenWhenTheInputArrivesBeforeAFixedTick() throws IOException {
        var rowan = animator();
        var input = new ActionInput();
        var hits = new ArrayList<SwordSwing.Contact>();
        var simulation = new PlaySimulation(null, 0, 0, (direction, moved) -> {
            var events = rowan.step(direction, moved);
            if (events.contact() != null) hits.add(events.contact());
        });
        input.keyDown(Input.Keys.J);
        assertTrue(input.takePress(Action.ATTACK) && rowan.request(SLASH));
        simulation.advance(8_000_000, 0, 0);
        input.clearPresses();
        assertEquals(IDLE, rowan.pose().clip());
        for (int i = 0; i < 20; i++) {
            input.keyDown(Input.Keys.J);
            if (input.takePress(Action.ATTACK)) rowan.request(SLASH);
            simulation.advance(85_000_000, 0, 0);
        }
        assertEquals(1, hits.size());
        assertEquals(IDLE, rowan.pose().clip());
    }

    @Test
    void unaffordableAttacksNeverEnterAnActionPoseOrEmitContact() throws IOException {
        var pools = resources();
        pools.stamina().drain(83); // 17 is below either action cost.
        var rowan = animator(pools);
        assertTrue(rowan.request(SLASH));
        var slash = rowan.step(WalkDirection.IDLE, false);
        assertEquals(CombatResources.Payment.NOT_ENOUGH_STAMINA, slash.rejected());
        assertNull(slash.started());
        assertNull(slash.contact());
        assertEquals(IDLE, rowan.pose().clip());
        assertEquals(17, pools.stamina().current());

        assertTrue(rowan.request(DODGE));
        var dodge = rowan.step(WalkDirection.EAST, true);
        assertEquals(CombatResources.Payment.NOT_ENOUGH_STAMINA, dodge.rejected());
        assertEquals(new Pose(TRAVEL, ActorFacing.EAST, 0), rowan.pose());
        assertEquals(17, pools.stamina().current());
        for (int i = 0; i < 60; i++) {
            var next = rowan.step(WalkDirection.IDLE, false);
            assertNull(next.started());
            assertNull(next.contact());
        }
        assertEquals(IDLE, rowan.pose().clip());
    }

    @Test
    void chargeHappensOnceAtStartAndCanceledRequestsDoNotSpend() throws IOException {
        var pools = resources();
        var rowan = animator(pools);
        assertTrue(rowan.request(DODGE));
        rowan.interrupt();
        rowan.step(WalkDirection.IDLE, false);
        assertEquals(100, pools.stamina().current());

        assertTrue(rowan.request(DODGE));
        assertEquals(DODGE, rowan.step(WalkDirection.IDLE, false).started());
        assertEquals(75, pools.stamina().current());
        for (int i = 0; i < 6; i++) rowan.step(WalkDirection.IDLE, false);
        assertEquals(75, pools.stamina().current());
        rowan.interrupt();
        assertEquals(IDLE, rowan.pose().clip());
        assertEquals(75, pools.stamina().current());
    }

    @Test
    void affordableDodgeCancelsStartupButCannotBypassACommittedSlash() throws IOException {
        var pools = resources();
        var rowan = animator(pools);
        assertTrue(rowan.request(SLASH));
        for (int i = 0; i < 10; i++) assertNull(rowan.step(WalkDirection.IDLE, false).contact());
        assertTrue(rowan.request(DODGE));
        var cancel = rowan.step(WalkDirection.IDLE, false);
        assertEquals(DODGE, cancel.started());
        assertNull(cancel.contact());
        assertEquals(57, pools.stamina().current());
        for (int i = 0; i < 22; i++) assertNull(rowan.step(WalkDirection.IDLE, false).contact());

        assertTrue(rowan.request(SLASH));
        for (int i = 0; i < 10; i++) assertNull(rowan.step(WalkDirection.IDLE, false).contact());
        assertNotNull(rowan.step(WalkDirection.IDLE, false).contact());
        int staminaAtContact = pools.stamina().current();
        for (int i = 0; i < 17; i++) {
            assertFalse(rowan.request(DODGE));
            assertFalse(rowan.request(SLASH));
            assertNull(rowan.step(WalkDirection.IDLE, false).contact());
        }
        assertEquals(staminaAtContact, pools.stamina().current());
        assertEquals(IDLE, rowan.pose().clip());
        assertTrue(rowan.request(DODGE));
        assertEquals(DODGE, rowan.step(WalkDirection.IDLE, false).started());
    }

    @Test
    void reportedLockRejectsInputsWithoutExtraCostsOrContact() throws IOException {
        var pools = resources();
        var rowan = animator(pools);
        assertEquals(18, rowan.actionStatus(SLASH).cost().stamina());
        assertEquals(25, rowan.actionStatus(DODGE).cost().stamina());
        assertTrue(rowan.request(SLASH));
        rowan.step(WalkDirection.IDLE, false);
        assertTrue(rowan.actionStatus(DODGE).ready(), "startup allows dodge cancel");
        for (int i = 0; i < 10; i++) rowan.step(WalkDirection.IDLE, false);
        float remaining = rowan.actionStatus(DODGE).lockFraction();
        assertTrue(remaining > 0f && remaining < 1f);
        assertFalse(rowan.actionStatus(SLASH).ready());
        assertFalse(rowan.request(DODGE));
        assertFalse(rowan.request(SLASH));
        var tick = rowan.step(WalkDirection.IDLE, false);
        assertNull(tick.started());
        assertNull(tick.contact());
        assertTrue(rowan.actionStatus(DODGE).lockFraction() < remaining);
        assertEquals(82, pools.stamina().current());
    }

    @Test
    void unaffordableDodgeDoesNotCancelAnExistingStartup() throws IOException {
        var pools = resources();
        pools.stamina().drain(70);
        var rowan = animator(pools);
        assertTrue(rowan.request(SLASH));
        rowan.step(WalkDirection.IDLE, false);
        assertTrue(rowan.request(DODGE));
        var rejected = rowan.step(WalkDirection.IDLE, false);
        assertEquals(CombatResources.Payment.NOT_ENOUGH_STAMINA, rejected.rejected());
        assertEquals(SLASH, rowan.pose().clip());
        for (int i = 0; i < 8; i++) assertNull(rowan.step(WalkDirection.IDLE, false).contact());
        assertNotNull(rowan.step(WalkDirection.IDLE, false).contact());
    }

    @Test
    void actualRowanSlashScansThroughTheActiveWindowWithoutRepeatingDamage() throws IOException {
        var rowan = animator();
        var hitbox = new HitDetection.Bounds(0, 0, 32, 16);
        var attacker = new HitDetection.Attacker(1, Faction.PLAYER, CombatAttributes.ROWAN_BASE);
        var foe = new HitDetection.Target(2, Faction.ENEMY, hitbox, new ResourcePool(100),
            new DamageFormula.Defense(0, Map.of()));
        var profile = new DamageFormula.Profile(19, Map.of());
        assertTrue(rowan.request(SLASH));
        for (int tick = 1; tick <= 28; tick++) {
            var events = rowan.step(WalkDirection.IDLE, false);
            var hits = rowan.resolveSlashHits(attacker, profile, hitbox, List.of(foe));
            assertEquals(tick == 11 ? 1 : 0, hits.size(), "tick " + tick);
            assertEquals(tick == 11, events.contact() != null);
        }
        assertEquals(81, foe.health().current());
    }

    @Test
    void cursorAimSelectsTheAttackRowAndStaysLockedDuringTheCut() throws IOException {
        var rowan = animator();
        rowan.step(WalkDirection.WEST, true);
        assertTrue(rowan.requestSlash(new io.github.nikeschuh.rogueknight.combat.SwordArc.Direction(8, 3)));
        assertEquals(SLASH, rowan.step(WalkDirection.WEST, true).started());
        assertEquals(ActorFacing.EAST, rowan.pose().facing());
        assertTrue(rowan.activeSwordArc(10, 20).isEmpty());
        for (int i = 0; i < 10; i++) rowan.step(WalkDirection.NORTH, true);
        var arc = rowan.activeSwordArc(10, 20).orElseThrow();
        assertEquals(ActorFacing.EAST, rowan.pose().facing());
        assertEquals(8.0 / Math.sqrt(73), arc.direction().x(), 1e-10);
        assertEquals(3.0 / Math.sqrt(73), arc.direction().y(), 1e-10);
    }

    @Test
    void damageIsBlockedOnBothInclusiveBoundaryTicksButNotImmediatelyOutside() throws IOException {
        var pools = resources();
        var rowan = animator(pools);
        rowan.request(DODGE);
        var box = new HitDetection.Bounds(0, 0, 16, 10);
        var attacker = new HitDetection.Attacker(2, Faction.ENEMY, CombatAttributes.ROWAN_BASE);
        var profile = new DamageFormula.Profile(8, Map.of());
        var target = new HitDetection.Target(1, Faction.PLAYER, box, pools.health(),
            new DamageFormula.Defense(0, Map.of()), rowan::dodgeInvulnerable);
        for (int tick = 1; tick <= 15; tick++) {
            rowan.step(WalkDirection.IDLE, false);
            assertEquals(tick >= 5 && tick <= 13, rowan.dodgeInvulnerable(), "tick " + tick);
            if (tick != 4 && tick != 5 && tick != 13 && tick != 14) continue;
            var incoming = new AttackState();
            incoming.start(new AttackState.Timing(1, 1, 1));
            incoming.step();
            assertEquals(tick == 4 || tick == 14 ? 1 : 0,
                HitDetection.resolve(incoming, attacker, profile, box, List.of(target)).size(), "tick " + tick);
        }
        assertEquals(84, pools.health().current());
        assertEquals(75, pools.stamina().current());
    }

    @Test
    void lingeringEnemyAttackDoesNotSpendItsHitWhileRowanIsInvulnerable() throws IOException {
        var pools = resources();
        var rowan = animator(pools);
        rowan.request(DODGE);
        var box = new HitDetection.Bounds(0, 0, 16, 10);
        var attacker = new HitDetection.Attacker(2, Faction.ENEMY, CombatAttributes.ROWAN_BASE);
        var target = new HitDetection.Target(1, Faction.PLAYER, box, pools.health(),
            new DamageFormula.Defense(0, Map.of()), rowan::dodgeInvulnerable);
        var attack = new AttackState();
        for (int tick = 1; tick <= 15; tick++) {
            rowan.step(WalkDirection.IDLE, false);
            if (tick == 5) attack.start(new AttackState.Timing(1, 20, 1));
            attack.step();
            assertEquals(tick == 14 ? 1 : 0, HitDetection.resolve(attack, attacker,
                new DamageFormula.Profile(8, Map.of()), box, List.of(target)).size(), "tick " + tick);
        }
        assertEquals(92, pools.health().current());
    }

    @Test
    void dodgeMovesInItsLockedDirectionAndUsesTheNormalWallSweep() throws IOException {
        for (boolean blocked : List.of(false, true)) {
            var rowan = animator();
            var solids = blocked ? List.of(new RoomMap.Box(31, 30, 8, 24)) : List.<RoomMap.Box>of();
            var play = new PlaySimulation(new FootCollision(120, 120, solids), 10, 40, rowan::step,
                CombatAttributes.forRowan(), rowan::actionMotion);
            rowan.step(WalkDirection.EAST, false);
            rowan.request(DODGE);
            for (int tick = 1; tick <= 21; tick++) play.step(0, 0);
            assertEquals(blocked ? 23.0 : 41.5, play.x(), 1e-8);
            assertEquals(40, play.y(), 1e-8);
            assertFalse(rowan.dodgeInvulnerable());
            assertEquals(IDLE, rowan.pose().clip());
        }
    }

    @Test
    void staggerInterruptsTheSlashAndWeakHitsCannotExtendTheMovementLock() throws IOException {
        var rowan = animator();
        var play = new PlaySimulation(null, 0, 0, rowan::step, CombatAttributes.forRowan(), rowan::actionMotion);
        rowan.request(SLASH);
        play.step(0, 0);
        for (int i = 0; i < 3; i++) assertFalse(rowan.staggerImpact(8, 20));
        assertTrue(rowan.staggerImpact(8, 20));
        assertEquals(STAGGER, rowan.pose().clip());
        assertFalse(rowan.interruptTransient());
        for (int tick = 0; tick < 15; tick++) {
            assertFalse(rowan.request(SLASH));
            assertFalse(rowan.request(DODGE));
            play.step(1, 0);
            assertFalse(rowan.staggerImpact(8, 20));
            assertEquals(0, play.x(), 1e-8);
        }
        assertFalse(rowan.stunned());
        assertTrue(rowan.staggerGrace());
        for (int tick = 0; tick < 12; tick++) {
            play.step(1, 0);
            assertFalse(rowan.staggerImpact(8, 20));
        }
        assertEquals(TRAVEL, rowan.pose().clip());
        assertEquals(19.2, play.x(), 1e-8);
    }
}

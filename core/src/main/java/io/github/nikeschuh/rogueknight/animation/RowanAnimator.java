package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.animation.ReactionPlayer.Kind;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.StaggerMeter;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Cost;
import io.github.nikeschuh.rogueknight.combat.CombatResources.Payment;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import io.github.nikeschuh.rogueknight.combat.ShortSword;
import io.github.nikeschuh.rogueknight.simulation.WalkDirection;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation.Motion;

import java.util.Objects;
import java.util.List;
import java.util.Optional;

/** Selects Rowan's sole visible pose from resolved movement, facing, and fixed-tick actions. */
public final class RowanAnimator {
    public enum Clip { IDLE, TRAVEL, SLASH, DODGE, STAGGER, FALL }

    public record ActionStatus(Cost cost, Payment payment, boolean locked, float lockFraction) {
        public boolean ready() { return !locked && payment == Payment.PAID; }
    }

    public record Pose(Clip clip, ActorFacing facing, int index) {}
    public record TickEvents(Clip started, SwordSwing.Contact contact, Payment rejected) {
        private static final TickEvents NONE = new TickEvents(null, null, null);
    }

    private static final Cost SLASH_COST = ShortSword.cost();
    private static final Cost DODGE_COST = new Cost(0, 25);
    private static final double DODGE_PIXELS_PER_TICK = 3.5;
    private static final Motion DODGE_HOLD = new Motion(0, 0);

    private final ActorLocomotion locomotion;
    private final SwordSwing swing;
    private final ReactionPlayer reactions;
    private final CombatResources resources;
    private final StaggerMeter stagger = new StaggerMeter();
    private Clip pending;
    private Direction pendingAim;
    private Direction dodgeBearing;

    public RowanAnimator(ActorLocomotion locomotion, SwordSwing swing, ReactionPlayer reactions, CombatResources resources) {
        this.locomotion = locomotion;
        this.swing = swing;
        this.reactions = reactions;
        this.resources = Objects.requireNonNull(resources);
    }

    /** Latches the highest-priority request until the next simulation tick. */
    public boolean request(Clip action) {
        Objects.requireNonNull(action, "action");
        if (priority(action) == 0) throw new IllegalArgumentException("Expected a one-shot action");
        Clip current = pose().clip();
        if (locked(action, current)) return false;
        pending = action;
        pendingAim = null;
        return true;
    }

    /** Latches the cursor bearing at input time; null falls back to Rowan's movement facing. */
    public boolean requestSlash(Direction aim) {
        if (!request(Clip.SLASH)) return false;
        pendingAim = aim;
        return true;
    }

    public ActionStatus actionStatus(Clip action) {
        Cost cost = costOf(action);
        if (cost == null) throw new IllegalArgumentException("Expected slash or dodge");
        Clip current = pose().clip();
        boolean locked = locked(action, current);
        float remaining = 0f;
        if (locked) {
            if (current == Clip.FALL || priority(action) <= priority(pending)) remaining = 1f;
            else if (current == Clip.SLASH) remaining = swing.remainingFraction();
            else remaining = reactions.remainingFraction();
        }
        return new ActionStatus(cost, resources.quote(cost), locked, remaining);
    }

    private static Cost costOf(Clip action) {
        return action == Clip.SLASH ? SLASH_COST : action == Clip.DODGE ? DODGE_COST : null;
    }

    private boolean locked(Clip action, Clip current) {
        return priority(action) <= priority(pending) || !canStart(action, current);
    }

    private boolean canStart(Clip action, Clip current) {
        return switch (action) {
            case SLASH -> priority(current) == 0;
            case DODGE -> priority(current) == 0 || (current == Clip.SLASH && swing.canCancel());
            case STAGGER -> current != Clip.STAGGER && current != Clip.FALL;
            case FALL -> current != Clip.FALL;
            default -> false;
        };
    }

    private static int priority(Clip clip) {
        if (clip == null) return 0;
        return switch (clip) {
            case IDLE, TRAVEL -> 0;
            case SLASH -> 1;
            case DODGE -> 2;
            case STAGGER -> 3;
            case FALL -> 4;
        };
    }

    public TickEvents step(WalkDirection direction, boolean moved) {
        if (fallenOrFalling() || stagger.stunned()) locomotion.step(WalkDirection.IDLE, false);
        else locomotion.step(direction, moved);

        Clip started = pending;
        Direction aim = pendingAim;
        pending = null;
        pendingAim = null;
        Payment rejected = null;
        Cost cost = costOf(started);
        if (cost != null) {
            var payment = resources.tryPay(cost);
            if (payment != Payment.PAID) {
                rejected = payment;
                started = null;
            }
        }
        if (started == Clip.SLASH) {
            if (aim == null) swing.start(locomotion.pose().facing());
            else swing.start(ActorFacing.fromAim(aim), aim);
        } else if (started != null) {
            ActorFacing facing = pose().facing();
            if (started == Clip.DODGE) {
                // Travel uses the full eight-way input; a stationary dodge uses the visible facing.
                boolean moving = direction != WalkDirection.IDLE;
                dodgeBearing = moving ? new Direction(direction.unitX(), direction.unitY()) : facing.direction();
                facing = ActorFacing.fromAim(dodgeBearing);
                swing.cancelBeforeContact();
            } else {
                // Forced damage reactions are distinct from a voluntary dodge cancel.
                swing.reset();
            }
            reactions.start(kind(started), facing);
        }
        boolean acting = reactions.active() || swing.active();
        reactions.step();
        var contact = swing.step().orElse(null);
        stagger.step();
        resources.step(acting);
        return started == null && contact == null && rejected == null
            ? TickEvents.NONE : new TickEvents(started, contact, rejected);
    }

    /** Resolves world-space hitboxes on the current tick of Rowan's actual slash. */
    public List<Hit> resolveSlashHits(Attacker attacker, Profile profile, Bounds hitbox, Iterable<Target> targets) {
        return swing.resolveHits(attacker, profile, hitbox, targets);
    }

    public Optional<SwordArc> activeSwordArc(double x, double y) { return swing.arc(x, y); }

    public List<Hit> resolveSwordArc(Attacker attacker, SwordArc arc, Iterable<Bounds> solids, Iterable<Target> targets) {
        return swing.resolveArcHits(attacker, arc, solids, targets);
    }

    /** The tuck and roll frames are protected; compression and rise remain vulnerable. */
    public boolean dodgeInvulnerable() {
        return reactions.kind() == Kind.DODGE && (reactions.frameIndex() == 1 || reactions.frameIndex() == 2);
    }

    /** Null lets ordinary locomotion drive movement. Stun and wind-up/settling holds prevent walking. */
    public Motion actionMotion() {
        if (stagger.stunned()) return DODGE_HOLD;
        if (reactions.kind() != Kind.DODGE) return null;
        if (!dodgeInvulnerable()) return DODGE_HOLD;
        return new Motion(dodgeBearing.x() * DODGE_PIXELS_PER_TICK, dodgeBearing.y() * DODGE_PIXELS_PER_TICK);
    }

    public Pose pose() {
        if (reactions.active()) return new Pose(clip(reactions.kind()), reactions.facing(), reactions.frameIndex());
        if (swing.active()) return new Pose(Clip.SLASH, swing.facing(), swing.frameIndex());
        var base = locomotion.pose();
        return new Pose(base.moving() ? Clip.TRAVEL : Clip.IDLE, base.facing(), base.index());
    }

    public boolean footfall() { return pose().clip() == Clip.TRAVEL && locomotion.footfall(); }

    public boolean finishedFall() { return reactions.finishedFall(); }

    public boolean fallenOrFalling() {
        return pending == Clip.FALL || reactions.kind() == Kind.FALL;
    }

    /** Call with the poise strength of a landed hit; dodge immunity is resolved before this. */
    public boolean staggerImpact(int strength, int resistancePercent) {
        if (fallenOrFalling() || !stagger.impact(strength, resistancePercent)) return false;
        ActorFacing facing = pose().facing();
        pending = null;
        pendingAim = null;
        swing.reset();
        if (reactions.kind() == Kind.STAGGER) reactions.reset(); // Replace a developer-only preview.
        reactions.start(Kind.STAGGER, facing);
        return true;
    }

    public boolean stunned() { return stagger.stunned(); }
    public boolean staggerGrace() { return stagger.inGrace(); }
    public double staggerBuildup() { return stagger.buildupPoints(); }

    /** Forced reset for a room change or development reset, not a way to escape a live stun. */
    public void interrupt() {
        stagger.reset();
        cancelPose();
    }

    private void cancelPose() {
        ActorFacing facing = pose().facing();
        pending = null;
        pendingAim = null;
        swing.reset();
        reactions.reset();
        locomotion.resetIdle(facing);
    }

    /** Pausing cancels transient actions but does not revive Rowan from a completed fall. */
    public void restoreFacing(ActorFacing facing) {
        interrupt();
        locomotion.resetIdle(facing);
    }

    public boolean interruptTransient() {
        if (fallenOrFalling() || stagger.stunned()) return false;
        boolean changed = pose().clip() != Clip.IDLE || pending != null;
        if (changed) cancelPose();
        return changed;
    }

    private static Kind kind(Clip clip) {
        return switch (clip) {
            case DODGE -> Kind.DODGE;
            case STAGGER -> Kind.STAGGER;
            case FALL -> Kind.FALL;
            default -> throw new IllegalArgumentException("Not a reaction: " + clip);
        };
    }

    private static Clip clip(Kind kind) {
        return switch (kind) {
            case DODGE -> Clip.DODGE;
            case STAGGER -> Clip.STAGGER;
            case FALL -> Clip.FALL;
        };
    }
}

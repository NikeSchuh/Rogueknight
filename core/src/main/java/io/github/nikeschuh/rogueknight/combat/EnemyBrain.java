package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Signal;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;

import java.util.List;
import java.util.Objects;

/** Shared enemy combat controller. Movement/navigation and rendering consume its decisions. */
public final class EnemyBrain {
    public enum State { IDLE, PURSUE, TELEGRAPH, EXECUTE, RECOVER }

    public record Decision(State state, Point destination, Point lockedAim, boolean contact, int ticksUntilContact) {}

    private final EnemyPerception perception;
    private final Timing timing;
    private final double attackRange;
    private final AttackState attack = new AttackState();
    private final StaggerMeter stagger = new StaggerMeter();
    private Point aim;

    public EnemyBrain(EnemyPerception perception, Timing timing, double attackRange) {
        this.perception = Objects.requireNonNull(perception, "perception");
        this.timing = Objects.requireNonNull(timing, "attack timing");
        if (!(attackRange > 0) || !Double.isFinite(attackRange)) throw new IllegalArgumentException("Invalid attack range");
        this.attackRange = attackRange;
    }

    /** Evaluates perception when free, then runs the full timed sequence without retargeting. */
    public Decision step(Point observer, Point target, boolean noisy, Iterable<Bounds> solids) {
        if (stagger.stunned()) {
            stagger.step();
            return new Decision(State.RECOVER, null, null, false, 0);
        }
        stagger.step();

        if (attack.phase() != AttackState.Phase.READY) {
            boolean contact = attack.step();
            if (attack.phase() != AttackState.Phase.READY) return attackDecision(contact);
            aim = null;
            // Do not start a new attack on the same tick the previous recovery ends.
            return new Decision(State.IDLE, null, null, false, 0);
        }

        if (target == null) return new Decision(State.IDLE, null, null, false, 0);
        var sensed = perception.sample(observer, target, noisy, solids);
        if (sensed.signal() == Signal.SIGHT && observer.distanceTo(target) <= attackRange) {
            aim = target;
            attack.start(timing);
            return attackDecision(false);
        }
        if (sensed.destination() != null) return new Decision(State.PURSUE, sensed.destination(), null, false, 0);
        return new Decision(State.IDLE, null, null, false, 0);
    }

    /** A landed stagger interrupts the telegraph before its scheduled contact. */
    public boolean impact(int poiseStrength, int resistancePercent) {
        if (!stagger.impact(poiseStrength, resistancePercent)) return false;
        if (!attack.cancelBeforeContact()) attack.reset();
        aim = null;
        return true;
    }

    public boolean stunned() { return stagger.stunned(); }

    public List<Hit> resolveArc(Attacker attacker, Profile profile, SwordArc area,
                                Iterable<Bounds> solids, Iterable<Target> targets) {
        return HitDetection.resolveArc(attack, attacker, profile, area, solids, targets);
    }

    public List<Hit> resolveGround(Attacker attacker, Profile profile, GroundFootprint footprint, Iterable<Target> targets) {
        return HitDetection.resolveGround(attack, attacker, profile, footprint, targets);
    }

    private Decision attackDecision(boolean contact) {
        var state = switch (attack.phase()) {
            case STARTUP -> State.TELEGRAPH;
            case ACTIVE -> State.EXECUTE;
            case RECOVERY -> State.RECOVER;
            case READY -> throw new IllegalStateException("No attack state while ready");
        };
        return new Decision(state, null, aim, contact, attack.ticksUntilContact());
    }
}

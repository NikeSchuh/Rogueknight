package io.github.nikeschuh.rogueknight.combat.ability;

import io.github.nikeschuh.rogueknight.combat.AttackState;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint.Circle;
import io.github.nikeschuh.rogueknight.combat.HitDetection;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SolidOcclusion;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Room-local Tech device. Placement snapshots stats; each trap springs on one eligible hostile. */
public final class SpringSnareAbility {
    public static final ContentId ID = new ContentId("rogueknight:ability/spring-snare");
    public static final Profile PROFILE = new Profile(5, Map.of(Attribute.TECH, 0.8));
    public static final double RANGE = 64;
    public static final double TRIGGER_RADIUS = 12;
    public static final int MAX_ACTIVE = 2;
    public static final int LIFETIME_TICKS = 360;
    private static final double MIN_SEPARATION = 8;
    private static final AttackState.Timing CONTACT = new AttackState.Timing(1, 1, 1);

    public record Triggered(Circle circle, Hit hit) {}

    private static final class Snare {
        final Circle circle;
        final Attacker owner;
        int remaining = LIFETIME_TICKS;

        Snare(Point center, Attacker owner) {
            circle = new Circle(center, TRIGGER_RADIUS);
            this.owner = owner;
        }
    }

    private final Profile profile;
    private final List<Snare> active = new ArrayList<>(MAX_ACTIVE);

    public SpringSnareAbility() { this(PROFILE); }

    public SpringSnareAbility(Profile profile) {
        this.profile = Objects.requireNonNull(profile, "damage profile");
    }

    public boolean canPlace(Point origin, Point center, Bounds room, List<Bounds> solids) {
        if (active.size() >= MAX_ACTIVE || distance(origin, center) > RANGE
            || !fits(origin, room, 0) || !fits(center, room, TRIGGER_RADIUS)) return false;
        for (Bounds solid : solids) {
            double nearX = Math.max(solid.left(), Math.min(center.x(), solid.left() + solid.width()));
            double nearY = Math.max(solid.bottom(), Math.min(center.y(), solid.bottom() + solid.height()));
            if (Math.hypot(center.x() - nearX, center.y() - nearY) <= TRIGGER_RADIUS) return false;
        }
        if (!SolidOcclusion.clear(origin.x(), origin.y(), center.x(), center.y(), solids)) return false;
        for (Snare snare : active) {
            if (distance(center, snare.circle.center()) < MIN_SEPARATION) return false;
        }
        return true;
    }

    /** Recheck the footprint at animation contact; a rejected placement never replaces an armed trap. */
    public boolean place(Point origin, Point center, Bounds room, List<Bounds> solids, Attacker owner) {
        Objects.requireNonNull(owner, "snare owner");
        if (!canPlace(origin, center, room, solids)) return false;
        active.add(new Snare(center, owner));
        return true;
    }

    /** Advances one gameplay tick, testing each snare on its final tick before expiry. */
    public List<Triggered> step(Iterable<Target> targets, List<Bounds> solids) {
        if (active.isEmpty()) return List.of();
        var ordered = new ArrayList<Target>();
        targets.forEach(ordered::add);
        ordered.sort(Comparator.comparingLong(Target::id));
        var triggers = new ArrayList<Triggered>(MAX_ACTIVE);
        for (Snare snare : List.copyOf(active)) {
            if (!active.contains(snare)) continue; // a damage listener may have reset the room
            Hit hit = trigger(snare, ordered, solids);
            if (hit != null) {
                active.remove(snare);
                triggers.add(new Triggered(snare.circle, hit));
            } else if (--snare.remaining == 0) {
                active.remove(snare);
            }
        }
        return List.copyOf(triggers);
    }

    /** Exact ground footprints used by the trigger; returned list is a read-only snapshot. */
    public List<Circle> active() { return active.stream().map(snare -> snare.circle).toList(); }

    /** Room exit, reload and reset must discard devices and their remaining lifetime. */
    public void clear() { active.clear(); }

    private Hit trigger(Snare snare, List<Target> targets, List<Bounds> solids) {
        AttackState attack = null;
        Point center = snare.circle.center();
        for (Target target : targets) {
            Bounds box = target.hurtbox();
            if (!snare.circle.reaches(box)) continue;
            if (!SolidOcclusion.clear(center.x(), center.y(), box.left() + box.width() / 2,
                box.bottom() + box.height() / 2, solids)) continue;
            if (attack == null) {
                attack = new AttackState();
                attack.start(CONTACT);
                attack.step();
            }
            var hits = HitDetection.resolveGround(attack, snare.owner, profile, snare.circle, List.of(target));
            if (!hits.isEmpty()) return hits.get(0);
        }
        return null;
    }

    private static boolean fits(Point point, Bounds bounds, double margin) {
        return point.x() - margin >= bounds.left() && point.y() - margin >= bounds.bottom()
            && point.x() + margin <= bounds.left() + bounds.width()
            && point.y() + margin <= bounds.bottom() + bounds.height();
    }

    private static double distance(Point from, Point to) {
        return Math.hypot(from.x() - to.x(), from.y() - to.y());
    }
}

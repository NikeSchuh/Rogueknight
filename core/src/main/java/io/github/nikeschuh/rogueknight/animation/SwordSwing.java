package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.combat.AttackState;
import io.github.nikeschuh.rogueknight.combat.AttackState.Phase;
import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.HitDetection;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ShortSword;
import io.github.nikeschuh.rogueknight.combat.SwordArc;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;

/** A single facing-locked slash. The combat phase selects the matching authored pose. */
public final class SwordSwing {
    public static final String CONTACT_EVENT = "blade-contact";

    public record Contact(ActorFacing facing, ActorClipData.Point hand, ActorClipData.Point blade) {}

    private final ActorClipData clip;
    private final Map<ActorFacing, Timing> timings = new EnumMap<>(ActorFacing.class);
    private final AttackState attack = new AttackState();
    private ActorFacing facing;
    private Direction aim;

    public SwordSwing(ActorClipData clip) {
        this.clip = clip;
        for (ActorFacing direction : ActorFacing.values()) {
            var frames = clip.clip(direction).frames();
            if (frames.size() != 3 || !CONTACT_EVENT.equals(frames.get(1).event())) {
                throw new IllegalArgumentException("Slash requires startup, contact, and recovery frames");
            }
            timings.put(direction, Timing.fromMillis(frames.get(0).durationMs(),
                frames.get(1).durationMs(), frames.get(2).durationMs()));
        }
    }

    boolean start(ActorFacing direction) {
        return start(direction, direction.direction());
    }

    boolean start(ActorFacing facing, Direction aim) {
        if (!attack.start(timings.get(facing))) return false;
        this.facing = facing;
        this.aim = aim;
        return true;
    }

    Optional<Contact> step() {
        if (!attack.step()) return Optional.empty();
        int index = frameIndex();
        return Optional.of(new Contact(facing, clip.anchor(facing, index, "weapon"),
            clip.anchor(facing, index, "bladeContact")));
    }

    List<Hit> resolveHits(Attacker attacker, Profile profile, Bounds hitbox, Iterable<Target> targets) {
        return HitDetection.resolve(attack, attacker, profile, hitbox, targets);
    }

    Optional<SwordArc> arc(double x, double y) {
        return phase() == Phase.ACTIVE ? Optional.of(ShortSword.arc(x, y, aim)) : Optional.empty();
    }

    List<Hit> resolveArcHits(Attacker attacker, SwordArc arc, Iterable<Bounds> solids, Iterable<Target> targets) {
        return HitDetection.resolveArc(attack, attacker, ShortSword.DAMAGE, arc, solids, targets);
    }

    public boolean active() { return attack.phase() != Phase.READY; }
    public ActorFacing facing() { return facing; }
    public Phase phase() { return attack.phase(); }
    float remainingFraction() { return attack.remainingFraction(); }
    boolean canCancel() { return attack.canCancel(); }
    boolean cancelBeforeContact() { return attack.cancelBeforeContact(); }
    public void reset() { attack.reset(); }

    public int frameIndex() {
        return switch (attack.phase()) {
            case STARTUP -> 0;
            case ACTIVE -> 1;
            case RECOVERY -> 2;
            case READY -> throw new IllegalStateException("No attack frame while ready");
        };
    }
}

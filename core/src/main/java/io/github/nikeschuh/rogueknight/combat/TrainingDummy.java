package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.DamageFormula.Channel;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.DamageResult;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;

import java.util.EnumMap;
import java.util.Objects;

/** A resettable practice target; the world does not award kill credit for it. */
public final class TrainingDummy {
    public enum Mode { CONFIGURED, ARMORED, VULNERABLE }

    private final long id;
    private final Bounds bounds;
    private final ResourcePool health;
    private final Defense configured;
    private Defense defense;
    private Mode mode = Mode.CONFIGURED;
    private DamageResult lastHit;

    public TrainingDummy(long id, Bounds bounds, int maximumHealth, Defense defense) {
        if (maximumHealth <= 0) throw new IllegalArgumentException("Training dummy health must be positive");
        this.id = id;
        this.bounds = Objects.requireNonNull(bounds, "dummy hurtbox");
        health = new ResourcePool(maximumHealth);
        configured = this.defense = Objects.requireNonNull(defense, "dummy defense");
    }

    public Target target() {
        return new Target(id, Faction.ENEMY, bounds, health, defense, () -> false, report -> lastHit = report);
    }

    public Defense defense() { return defense; }
    public ResourcePool health() { return health; }
    public Mode mode() { return mode; }
    public DamageResult lastHit() { return lastHit; }

    /** Presets adjust physical defenses without losing the configured elemental resistances. */
    public void cycleDefense() {
        mode = switch (mode) {
            case CONFIGURED -> Mode.ARMORED;
            case ARMORED -> Mode.VULNERABLE;
            case VULNERABLE -> Mode.CONFIGURED;
        };
        var resistances = new EnumMap<Channel, Integer>(Channel.class);
        resistances.putAll(configured.resistancePercent());
        if (mode == Mode.VULNERABLE) resistances.put(Channel.PHYSICAL, -50);
        defense = switch (mode) {
            case CONFIGURED -> configured;
            case ARMORED -> new Defense((int) Math.min(Integer.MAX_VALUE, configured.armor() + 100L), resistances);
            case VULNERABLE -> new Defense(0, resistances);
        };
        // Keep the old result until the next hit; it retains the modifiers actually used.
    }

    public void reset() {
        health.recover(health.capacity());
        lastHit = null;
    }
}

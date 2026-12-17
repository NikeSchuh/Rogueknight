package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.combat.AttackState.Timing;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CleanDodge;
import io.github.nikeschuh.rogueknight.combat.BossPhases;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Defense;
import io.github.nikeschuh.rogueknight.combat.DamageFormula.Profile;
import io.github.nikeschuh.rogueknight.combat.EnemyBrain;
import io.github.nikeschuh.rogueknight.combat.EnemyBrain.Decision;
import io.github.nikeschuh.rogueknight.combat.EnemyBrain.State;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Ranges;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.GroundFootprint;
import io.github.nikeschuh.rogueknight.combat.ImpactPush;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;
import io.github.nikeschuh.rogueknight.combat.SwordArc;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import io.github.nikeschuh.rogueknight.world.EnemyNavigation;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.ThreatTiers.Tier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Combat opponent shared by authored encounters and the development preview. */
final class EnemyCombatant {
    static final long PREVIEW_ID = 50;
    private final long id;
    private final String name;
    private static final int TELEGRAPH_TICKS = 40;
    private final EnemyBrain brain;
    private final EnemyNavigation navigation;
    private final FootCollision collision;
    private final ImpactPush impact = new ImpactPush();
    private final EnemyNavigation.Walker walker;
    private final ResourcePool health;
    private final Profile damage;
    private static final Profile PHASE_TWO_DAMAGE = new Profile(16, Map.of());
    private final BossPhases phases;
    private final List<BossPhases.Event> bossEvents = new ArrayList<>();
    private Decision decision;
    private int interrupted;
    private boolean warningStarted;
    private int shapeIndex;
    private GroundFootprint footprint;
    private final CleanDodge cleanDodge = new CleanDodge();
    private boolean sweepDodged;
    private GroundWarningRenderer warning;

    EnemyCombatant(RoomMap room) {
        this(room, room.spawns().get("bellguard"), PREVIEW_ID, "Ashwick Bellguard", 72, true, 12);
    }

    EnemyCombatant(RoomMap room, RoomMap.Spawn spawn, long id, String name, int baseHealth, Tier threat) {
        this(room, spawn, id, name, threat.scaleHealth(baseHealth), false, threat.scaleDamage(5));
    }

    private EnemyCombatant(RoomMap room, RoomMap.Spawn spawn, long id, String name, int hp, boolean preview, double baseDamage) {
        this.id = id;
        this.name = name;
        health = new ResourcePool(hp);
        phases = preview ? new BossPhases(id, hp, List.of(60)) : null;
        var home = new Point(spawn.x(), spawn.y());
        var ranges = preview ? new Ranges(118, 72, 128) : new Ranges(82, 50, 110);
        damage = new Profile(baseDamage, Map.of());
        brain = new EnemyBrain(new EnemyPerception(home, ranges), new Timing(TELEGRAPH_TICKS, 5, 20), 30);
        collision = FootCollision.forRoom(room);
        navigation = new EnemyNavigation(collision, 1);
        walker = new EnemyNavigation.Walker(id, home, home);
    }

    Target target() {
        var p = walker.position();
        return new Target(id, Faction.ENEMY, new Bounds(p.x() - 7, p.y() - 6, 14, 12), health,
            new Defense(0, Map.of()), () -> false, report -> {
                if (phases != null) {
                    var triggered = phases.observeHealth(health.current());
                    for (var event : triggered) {
                        if (event instanceof BossPhases.PhaseEntered) shapeIndex = 2;
                    }
                    bossEvents.addAll(triggered);
                }
                if (health.current() > 0 && brain.impact(report.hit().healthLost(), 0)
                    && decision != null && decision.state() == State.TELEGRAPH) interrupted++;
            });
    }

    List<Hit> step(Point player, boolean noisy, List<Bounds> walls, Target playerTarget) {
        warningStarted = false;
        sweepDodged = false;
        if (health.current() == 0) return List.of();
        var push = impact.step();
        if (push != null) walker.displace(collision, push.dx(), push.dy());
        decision = brain.step(walker.position(), player, noisy, walls);
        if (decision.state() == State.TELEGRAPH && footprint == null) {
            lockWarning(walls);
            cleanDodge.beginSweep();
            warningStarted = true;
        }
        if (decision.state() != State.TELEGRAPH && decision.state() != State.EXECUTE) {
            if (footprint instanceof GroundFootprint.Wedge) sweepDodged = cleanDodge.finishSweep();
            footprint = null;
            warning = null;
        }
        if (decision.destination() != null) {
            walker.destination(decision.destination());
            if (push == null) navigation.step(List.of(walker));
        } else {
            walker.stop();
        }
        if (decision.state() != State.EXECUTE || footprint == null) return List.of();
        var hits = brain.resolveGround(new Attacker(id, Faction.ENEMY, CombatAttributes.ROWAN_BASE), phases != null && phases.phase() > 1 ? PHASE_TWO_DAMAGE : damage,
            footprint, List.of(playerTarget));
        if (footprint instanceof GroundFootprint.Wedge sweep) cleanDodge.sample(sweep, playerTarget, hits);
        return hits;
    }

    private void lockWarning(List<Bounds> walls) {
        Point p = walker.position();
        Point aim = decision.lockedAim();
        double dx = aim.x() - p.x();
        double dy = aim.y() - p.y();
        Direction direction = dx == 0 && dy == 0 ? new Direction(0, -1) : new Direction(dx, dy);
        footprint = switch (shapeIndex++ % 3) {
            case 0 -> new GroundFootprint.Wedge(new SwordArc(p.x(), p.y(), direction, 34, Math.toRadians(45)), walls);
            case 1 -> new GroundFootprint.Circle(aim, 18);
            default -> new GroundFootprint.Lane(p, direction, 46, 8, walls);
        };
        warning = new GroundWarningRenderer(footprint, p);
    }

    List<BossPhases.Event> drainBossEvents() {
        var events = List.copyOf(bossEvents);
        bossEvents.clear();
        return events;
    }

    String name() { return name; }

    String status() {
        if (health.current() == 0) return "Enemy: Defeated";
        String state = brain.stunned() ? "RECOVER (staggered)" : decision == null ? "IDLE" : decision.state().toString();
        return "Enemy: " + state + " | Interrupted: " + interrupted;
    }

    boolean sweepDodged() { return sweepDodged; }

    boolean warningStarted() { return warningStarted; }

    Point position() { return walker.position(); }

    Point attackOrigin() {
        return footprint instanceof GroundFootprint.Circle circle ? circle.center() : walker.position();
    }

    void pushFrom(Point source) {
        if (health.current() > 0) impact.start(source, walker.position());
    }

    private boolean warningVisible() { return health.current() > 0 && warning != null && !brain.stunned(); }

    void drawWarning(SpriteBatch batch, Texture pixel, boolean reduced) {
        if (warningVisible()) {
            warning.drawFill(batch, pixel, decision.ticksUntilContact(), TELEGRAPH_TICKS,
                decision.state() == State.EXECUTE, reduced);
        }
    }

    void protectFog(SpriteBatch batch, Texture pixel) {
        if (warningVisible()) {
            warning.protectFog(batch, pixel);
            drawCue(batch, pixel);
        }
    }

    void protectWarning(SpriteBatch batch, Texture pixel) {
        if (warningVisible()) {
            warning.protectOutline(batch, pixel);
            drawCue(batch, pixel);
        }
    }

    Bounds cueBounds() {
        return warningVisible() && decision.state() == State.TELEGRAPH ? warning.cueBounds() : null;
    }

    void drawCue(SpriteBatch batch, Texture pixel) {
        if (cueBounds() != null) warning.drawCue(batch, pixel, decision.ticksUntilContact(), TELEGRAPH_TICKS);
    }

    void draw(SpriteBatch batch, Texture pixel, boolean flashing) {
        var p = walker.position();
        CombatPreview.dummies(batch, pixel, List.of(target()), id -> flashing);
        if (brain.stunned()) CombatPreview.stunMarks(batch, pixel, p.x(), p.y());
    }

    long id() { return id; }
}

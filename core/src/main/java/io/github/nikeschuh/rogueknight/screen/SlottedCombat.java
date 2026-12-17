package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import io.github.nikeschuh.rogueknight.animation.ActorClipData.ActionArt;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.ClipPlayer;
import io.github.nikeschuh.rogueknight.assets.ActorSpriteSet.Sprite;
import io.github.nikeschuh.rogueknight.assets.CombatArtSprites;
import io.github.nikeschuh.rogueknight.assets.PixelEffects;
import io.github.nikeschuh.rogueknight.assets.PixelEffects.Kind;
import io.github.nikeschuh.rogueknight.audio.AbilityAudio;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Hit;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import io.github.nikeschuh.rogueknight.combat.ability.LongbowAbility;
import io.github.nikeschuh.rogueknight.combat.ability.SacredBoltAbility;
import io.github.nikeschuh.rogueknight.combat.ability.SpringSnareAbility;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Fixed-tick owner of quick-slot combat. Active room objects never enter saves. */
final class SlottedCombat {
    private static final CombatResources.Cost SNARE_COST = new CombatResources.Cost(0, 10);
    private static final int SHOT_LIMIT = 12;
    private static final int FX_LIMIT = 12;
    private final AbilityAudio audio;
    private final boolean traceAudio;
    private final LongbowAbility bow = new LongbowAbility();
    private final SpringSnareAbility snares = new SpringSnareAbility();
    private final List<Shot> shots = new ArrayList<>(SHOT_LIMIT);
    private final TransientEffectPool sacredBursts = new TransientEffectPool(FX_LIMIT);
    private final TransientEffectPool springBursts = new TransientEffectPool(FX_LIMIT);
    private Action heldBowSlot;
    private ActorFacing facing;
    private Direction aim;
    private ActionArt art;
    private ClipPlayer animation;
    private CombatProjectile pendingArrow;
    private SacredBoltAbility.PreparedCast pendingBolt;
    private Point snarePoint;
    private int boltCooldown, snareCooldown;
    private long clock;

    private static final class Shot {
        final CombatProjectile projectile;
        final boolean bolt;
        final Direction direction;
        Point position;
        Shot(CombatProjectile projectile, boolean bolt, Direction direction, Point position) {
            this.projectile = projectile; this.bolt = bolt; this.direction = direction; this.position = position;
        }
    }

    SlottedCombat(AbilityAudio audio, boolean traceAudio) {
        this.audio = audio;
        this.traceAudio = traceAudio;
    }

    private void cue(AbilityAudio.Cue cue, Point point) {
        boolean played = audio.play(cue, 1L, point);
        if (traceAudio) Gdx.app.log("Ability audio", cue + " tick=" + clock + " played=" + played);
    }

    private void stopBowAudio() {
        if (audio.stopBowHold() && traceAudio) Gdx.app.log("Ability audio", "BOW_TENSION_STOP tick=" + clock);
    }

    boolean acting() { return animation != null; }
    Action heldBowSlot() { return heldBowSlot; }

    boolean start(Ability ability, Action slot, Point origin, Point ground, Direction direction,
                  Bounds room, List<Bounds> walls, CombatResources resources, CombatArtSprites assets) {
        if (acting() || (ability != Ability.SPRING_SNARE && shots.size() >= SHOT_LIMIT)) return false;
        switch (ability) {
            case LONG_BOW -> {
                if (!bow.begin(resources)) return false;
                heldBowSlot = slot;
                boolean tensionPlayed = audio.beginBowHold();
                if (traceAudio) Gdx.app.log("Ability audio", "BOW_TENSION_START tick=" + (clock + 1)
                    + " played=" + tensionPlayed);
            }
            case SACRED_BOLT -> {
                if (boltCooldown > 0) return false;
                var start = SacredBoltAbility.begin(resources);
                if (start.cast().isEmpty()) return false;
                pendingBolt = start.cast().orElseThrow();
                boltCooldown = SacredBoltAbility.DATA.cooldownTicks();
            }
            case SPRING_SNARE -> {
                if (snareCooldown > 0 || !snares.canPlace(origin, ground, room, walls)
                    || resources.tryPay(SNARE_COST) != CombatResources.Payment.PAID) return false;
                snarePoint = ground;
                snareCooldown = 45;
            }
            default -> { return false; }
        }
        aim = direction;
        facing = ActorFacing.fromAim(direction);
        play(switch (ability) {
            case LONG_BOW -> ActionArt.BOW_DRAW;
            case SACRED_BOLT -> ActionArt.FOCUS_CAST;
            case SPRING_SNARE -> ActionArt.DEVICE_PLACE;
            default -> throw new IllegalStateException();
        }, assets);
        return true;
    }

    private void play(ActionArt clip, CombatArtSprites assets) {
        art = clip;
        animation = new ClipPlayer(assets.data(clip).clip(facing));
    }

    void interrupt() {
        bow.cancel();
        stopBowAudio();
        heldBowSlot = null;
        pendingArrow = null;
        pendingBolt = null;
        snarePoint = null;
        animation = null;
    }

    void resetRoom() {
        interrupt();
        snares.clear();
        shots.clear();
        sacredBursts.clear();
        springBursts.clear();
        boltCooldown = snareCooldown = 0;
        clock = 0;
    }

    void step(boolean bowHeld, boolean available, Point origin, Direction currentAim,
              Bounds room, List<Bounds> walls, List<Target> targets, Attacker actor,
              CombatResources resources, CombatArtSprites assets,
              BiConsumer<Hit, Point> contact, Consumer<String> message) {
        clock++;
        if (boltCooldown > 0) boltCooldown--;
        if (snareCooldown > 0) snareCooldown--;
        if (!available) interrupt();
        if (bow.charging()) {
            aim = currentAim;
            var newFacing = ActorFacing.fromAim(aim);
            if (newFacing != facing) {
                facing = newFacing;
                play(art, assets);
            }
            if (bowHeld) bow.step();
            else {
                stopBowAudio();
                pendingArrow = bow.release(resources, actor, origin, aim).orElse(null);
                heldBowSlot = null;
                if (pendingArrow == null) interrupt();
                else play(ActionArt.BOW_LOOSE, assets);
            }
        }
        if (animation != null) {
            for (var event : animation.advanceTicks(1)) {
                switch (event.name()) {
                    case "release" -> {
                        if (pendingArrow != null) {
                            shots.add(new Shot(pendingArrow, false, aim, origin));
                            pendingArrow = null;
                            cue(AbilityAudio.Cue.BOW_RELEASE, origin);
                            report("Longbow released", message);
                        }
                    }
                    case "focus-ready" -> {
                        if (pendingBolt != null) {
                            pendingBolt.release(origin, aim, actor).ifPresent(shot -> {
                                shots.add(new Shot(shot, true, aim, origin));
                                cue(AbilityAudio.Cue.SPELL_RELEASE, origin);
                                report("Sacred bolt cast", message);
                            });
                            pendingBolt = null;
                        }
                    }
                    case "device-contact" -> {
                        if (snarePoint != null && snares.place(origin, snarePoint, room, walls, actor)) {
                            cue(AbilityAudio.Cue.SPRING_ARM, snarePoint);
                            report("Spring snare armed", message);
                        }
                        snarePoint = null;
                    }
                    default -> throw new IllegalStateException("Unknown combat art event " + event.name());
                }
            }
            if (animation.complete()) {
                if (art == ActionArt.BOW_DRAW && bow.charging()) play(ActionArt.BOW_HOLD, assets);
                else interrupt();
            }
        }

        for (var it = shots.iterator(); it.hasNext();) {
            var shot = it.next();
            var step = shot.projectile.step(walls, targets);
            shot.position = step.to();
            if (step.hit() != null) {
                contact.accept(step.hit(), step.from());
                if (shot.bolt) burst(Kind.SACRED_IMPACT, step.to());
                report((shot.bolt ? "Sacred bolt" : "Arrow") + " hit: " + step.hit().healthLost(), message);
            } else if (step.status() == CombatProjectile.Status.WALL) {
                if (shot.bolt) burst(Kind.SACRED_IMPACT, step.to());
                report(shot.bolt ? "Sacred bolt fizzled on wall" : "Arrow stopped by wall", message);
            }
            if (step.status() != CombatProjectile.Status.FLYING) it.remove();
        }
        for (var trigger : snares.step(targets, walls)) {
            var at = trigger.circle().center();
            contact.accept(trigger.hit(), at);
            burst(Kind.SPRING_SNAP, at);
            cue(AbilityAudio.Cue.SPRING_SNAP, at);
            report("Spring snare snapped", message);
        }
        sacredBursts.expire(clock, 60);
        springBursts.expire(clock, 60);
    }

    private void report(String text, Consumer<String> display) {
        display.accept(text);
        Gdx.app.log("Quick combat", text);
    }

    private void burst(Kind kind, Point at) {
        (kind == Kind.SACRED_IMPACT ? sacredBursts : springBursts).add(at.x(), at.y(), clock);
    }

    Sprite sprite(CombatArtSprites assets, Sprite normal) {
        return animation == null ? normal : assets.sprite(art, facing, animation.frameIndex());
    }

    void draw(SpriteBatch batch, Texture pixel, PixelEffects effects, boolean decorative, boolean reduced) {
        batch.begin();
        try {
            for (var snare : snares.active()) {
                var c = snare.center();
                batch.setColor(.30f,.88f,.72f,.9f);
                for (int i=0;i<32;i++) {
                    double a = i * Math.PI / 16;
                    batch.draw(pixel, Math.round(c.x() + Math.cos(a) * snare.radius()),
                        Math.round(c.y() + Math.sin(a) * snare.radius()), 1, 1);
                }
                batch.draw(pixel, Math.round(c.x()-2), Math.round(c.y()-1), 4, 2);
            }
            for (var shot : shots) {
                float x=(float)shot.position.x(), y=(float)shot.position.y();
                if (decorative && !reduced && !shot.bolt) {
                    batch.setColor(1,1,1,1);
                    float angle=(float)Math.toDegrees(Math.atan2(shot.direction.y(), shot.direction.x()));
                    effects.drawRotated(batch, Kind.ARROW_TRAIL, x, y,
                        clock * 1000 / 60 % effects.durationMs(Kind.ARROW_TRAIL), angle);
                }
                if (shot.bolt) batch.setColor(.95f,.89f,1f,1);
                else batch.setColor(.89f,.91f,.86f,1);
                batch.draw(pixel, Math.round(x)-1, Math.round(y)-1, shot.bolt ? 3 : 2, 2);
            }
            if (decorative && !reduced) {
                batch.setColor(1,1,1,1);
                drawBursts(batch, effects, Kind.SACRED_IMPACT, sacredBursts);
                drawBursts(batch, effects, Kind.SPRING_SNAP, springBursts);
            }
        } finally {
            batch.setColor(1,1,1,1);
            batch.end();
        }
    }

    private void drawBursts(SpriteBatch batch, PixelEffects effects, Kind kind, TransientEffectPool pool) {
        for (int i = 0; i < pool.size(); i++) {
            var slot = pool.at(i);
            effects.draw(batch, kind, (float) slot.x, (float) slot.y, (clock - slot.tick) * 1000 / 60, false);
        }
    }

}

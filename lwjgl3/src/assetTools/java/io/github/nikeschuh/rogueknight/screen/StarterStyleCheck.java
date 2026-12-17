package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import io.github.nikeschuh.rogueknight.RogueknightGame;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.HitDetection;
import io.github.nikeschuh.rogueknight.combat.ShortSword;
import io.github.nikeschuh.rogueknight.combat.TrainingDummy;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout.Ability;
import io.github.nikeschuh.rogueknight.combat.ability.LongbowAbility;
import io.github.nikeschuh.rogueknight.combat.ability.SacredBoltAbility;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.knowledge.JournalNotes;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import java.lang.reflect.Field;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Native desktop QA: uses normal game loading, input and rendering. Test readback never mutates the game. */
public final class StarterStyleCheck extends ApplicationAdapter {
    private static final long SEED = Long.MIN_VALUE;
    private static final long RECOVERY_SAMPLE_TICKS = 120;
    private static final List<Ability> STYLES = List.of(Ability.SWORD, Ability.LONG_BOW, Ability.SACRED_BOLT, Ability.SPRING_SNARE);
    private static final Field SCREENS = field(RogueknightGame.class, "screens");
    private static final Field PLAY_SCREEN = field(RogueknightGame.class, "playScreen");
    private static final Field SIMULATION = field(ScaffoldScreen.class, "play");
    private static final Field RESOURCES = field(ScaffoldScreen.class, "resources");
    private static final Field ROWAN = field(ScaffoldScreen.class, "rowan");
    private static final Field SLOTTED = field(ScaffoldScreen.class, "slottedCombat");
    private static final Field TRAINING = field(ScaffoldScreen.class, "training");
    private static final Field ENEMIES = field(ScaffoldScreen.class, "encounterEnemies");
    private static final Field VIEW = field(ScaffoldScreen.class, "steadyWorldView");

    private final Path fixture;
    private RogueknightGame game;
    private long openedAt;
    private Trial trial;
    private int trialIndex;

    private StarterStyleCheck(Path fixture) { this.fixture = fixture; }

    @Override public void create() { startTrial(); }
    @Override public void resize(int width, int height) { if (game != null) game.resize(width, height); }

    private void startTrial() {
        var path = fixture.resolve("trial-" + trialIndex + ".json");
        var style = STYLES.get(trialIndex % STYLES.size());
        boolean live = trialIndex >= STYLES.size();
        var player = new SaveSnapshot.Player(RoomTravel.COURTYARD, live ? 125 : 183, live ? 212 : 202,
            ActorFacing.EAST, CombatAttributes.ROWAN_BASE, 100, 60, 100, 3);
        var save = new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, SEED,
            new SaveSnapshot.Shrine(RoomTravel.ENTRY, SaveSlots.OPENING_SHRINE), player, Map.of(),
            Map.of(new ContentId("rogueknight:flag/ashwick-preview-boss-cleared"), true), Set.of(), Map.of(),
            0, null, JournalNotes.EMPTY, new AbilityLoadout(List.of(style, Ability.DODGE, Ability.FLASK)));
        try { new SaveSlots(path, Clock.systemUTC()).write(1, save); }
        catch (IOException error) { throw new UncheckedIOException(error); }
        game = new RogueknightGame(false, false, false, () -> SEED, () -> null, path, "rogueknight-style-check");
        game.create();
        game.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        openedAt = System.nanoTime();
        trial = null;
    }

    @Override public void render() {
        require(System.nanoTime() - openedAt < 45_000_000_000L, "Timed out: trial " + trialIndex);
        var route = ((ScreenRouter) read(SCREENS, game)).route();
        if (route == Route.TITLE) {
            tap(Input.Keys.ENTER); // Continue, with exactly one fresh fixture slot.
            game.render();
        } else if (route == Route.PLAY) {
            if (trial == null) {
                trial = new Trial((ScaffoldScreen) read(PLAY_SCREEN, game),
                    STYLES.get(trialIndex % STYLES.size()), trialIndex >= STYLES.size());
            }
            trial.beforeFrame();
            game.render();
            if (trial.afterFrame()) {
                game.dispose();
                game = null;
                if (++trialIndex == STYLES.size() * 2) Gdx.app.exit();
                else startTrial();
            }
        } else game.render();
    }

    private record Sample(int focus, int stamina) {}

    private static final class Trial {
        private final Ability style;
        private final PlaySimulation sim;
        private final CombatResources resources;
        private final RowanAnimator rowan;
        private final SlottedCombat combat;
        private final WorldViewport view;
        private final TrainingDummy dummy;
        private final EnemyCombatant enemy;
        private final int originalHp;
        private final List<Integer> hits = new ArrayList<>();
        private Sample leaving;
        private long firstAction = -1;
        private long earliestRepeat;
        private long bowRelease = -1;
        private long killedAt = -1;
        private long sawRecovery = -1;
        private int attempts;
        private int priorHp;
        private int baseDamage;
        private int lowestFocus;
        private int lowestStamina;
        private boolean walking;

        Trial(ScaffoldScreen screen, Ability style, boolean live) {
            this.style = style;
            sim = (PlaySimulation) read(SIMULATION, screen);
            resources = (CombatResources) read(RESOURCES, screen);
            rowan = (RowanAnimator) read(ROWAN, screen);
            combat = (SlottedCombat) read(SLOTTED, screen);
            view = (WorldViewport) read(VIEW, screen);
            dummy = ((TrainingCourtyard) read(TRAINING, screen)).dummy();
            var enemies = (List<?>) read(ENEMIES, screen);
            require(enemies.size() == 2, "Expected the authored two-member watch");
            EnemyCombatant west = null;
            for (var entry : enemies) {
                var candidate = (EnemyCombatant) entry;
                if (candidate.position().x() == 112 && candidate.position().y() == 98) west = candidate;
            }
            require(!live || west != null, "Fixture seed did not place a west watch target");
            enemy = live ? west : null;
            originalHp = target().health().current();
            priorHp = originalHp;
            lowestFocus = resources.focus().current();
            lowestStamina = resources.stamina().current();
            require(enemy != null || originalHp == 150, "Expected the configured courtyard dummy");
        }

        HitDetection.Target target() { return enemy == null ? dummy.target() : enemy.target(); }

        void beforeFrame() {
            if (killedAt >= 0) return;
            var bounds = target().hurtbox();
            double cx = bounds.left() + bounds.width() / 2;
            double cy = bounds.bottom() + bounds.height() / 2;
            view.project(cx, cy).ifPresent(p -> Gdx.input.getInputProcessor().mouseMoved(
                (int) Math.round(p.x()), Gdx.graphics.getHeight() - (int) Math.round(p.y())));
            long tick = sim.ticks();
            if (firstAction < 0 && enemy != null) {
                // Both fixtures use the same common melee range and do not alter enemy placement.
                if (Math.hypot(cx - sim.x(), cy - sim.y()) > 25) {
                    if (!walking) {
                        Gdx.input.getInputProcessor().keyDown(Input.Keys.S);
                        walking = true;
                    }
                    return;
                }
                if (walking) Gdx.input.getInputProcessor().keyUp(Input.Keys.S);
                walking = false;
            }
            if (bowRelease >= 0) {
                if (tick >= bowRelease) {
                    Gdx.input.getInputProcessor().keyUp(Input.Keys.NUM_1);
                    bowRelease = -1;
                }
                return;
            }
            if (tick < earliestRepeat || view.bounds().width() == 0 || !affordable()
                    || combat.acting() || ((rowan.pose().clip() != RowanAnimator.Clip.IDLE)
                    && (rowan.pose().clip() != RowanAnimator.Clip.TRAVEL))) return;
            if (firstAction < 0) firstAction = tick;
            attempts++;
            require(attempts <= 20, "Excess attempts for " + style);
            if (style == Ability.LONG_BOW) {
                int heldTicks = enemy == null ? 30 : 12;
                Gdx.input.getInputProcessor().keyDown(Input.Keys.NUM_1);
                bowRelease = tick + heldTicks;
                earliestRepeat = tick + heldTicks + 25;
            } else {
                tap(Input.Keys.NUM_1);
                earliestRepeat = tick + switch (style) {
                    case SWORD -> 30;
                    case SACRED_BOLT -> 38;
                    case SPRING_SNARE -> 47;
                    default -> throw new AssertionError(style);
                };
            }
        }

        boolean afterFrame() {
            int hp = target().health().current();
            var now = new Sample(resources.focus().current(), resources.stamina().current());
            lowestFocus = Math.min(lowestFocus, now.focus());
            lowestStamina = Math.min(lowestStamina, now.stamina());
            require(resources.health().current() > 0, "Rowan fell during " + style);
            if (firstAction >= 0 && hp < priorHp) {
                hits.add(priorHp - hp);
                if (enemy == null) baseDamage = dummy.lastHit().breakdown().damage();
                priorHp = hp;
            }
            if (hp > 0 || firstAction < 0) return false;
            if (killedAt < 0) {
                killedAt = sim.ticks();
                leaving = now;
            }
            if (sawRecovery < 0 && (now.focus() > leaving.focus() || now.stamina() > leaving.stamina())) {
                sawRecovery = sim.ticks();
            }
            if (sim.ticks() - killedAt < RECOVERY_SAMPLE_TICKS) return false;
            require(hits.stream().mapToInt(Integer::intValue).sum() == originalHp && attempts == hits.size(),
                "Expected every accepted style action to hit " + style + ": " + hits + " after " + attempts);
            require((style == Ability.SACRED_BOLT ? lowestFocus < 60 : lowestStamina < 100) && sawRecovery >= 0,
                "No measured resource spend/recovery for " + style);
            System.out.printf(java.util.Locale.ROOT,
                "%s | %s | hp=%d | hit=%s | resolved=%d | minF=%d minS=%d | ttk=%d | killF=%d killS=%d"
                    + " | first+1=%d | recoveredF=%d recoveredS=%d | sample=%d%n",
                enemy == null ? "DUMMY" : "WATCH " + enemy.name(), style, originalHp, hits, baseDamage,
                lowestFocus, lowestStamina, killedAt - firstAction, leaving.focus(), leaving.stamina(),
                sawRecovery - killedAt, now.focus() - leaving.focus(), now.stamina() - leaving.stamina(), sim.ticks() - killedAt);
            return true;
        }

        private boolean affordable() {
            return resources.quote(switch (style) {
                case SWORD -> ShortSword.cost();
                case LONG_BOW -> LongbowAbility.COST;
                case SACRED_BOLT -> SacredBoltAbility.DATA.cost();
                case SPRING_SNARE -> new CombatResources.Cost(0, 10);
                default -> throw new AssertionError(style);
            }) == CombatResources.Payment.PAID;
        }
    }

    private static void tap(int key) {
        var input = Gdx.input.getInputProcessor();
        input.keyDown(key);
        input.keyUp(key);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            var result = owner.getDeclaredField(name);
            result.setAccessible(true);
            return result;
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static Object read(Field field, Object owner) {
        try { return field.get(owner); }
        catch (IllegalAccessException error) { throw new AssertionError(error); }
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new IllegalStateException(message);
    }

    @Override public void dispose() { if (game != null) game.dispose(); }

    public static void main(String[] args) throws IOException {
        var fixture = Files.createTempDirectory("rogueknight-style-check-");
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Rogueknight Starter Style Check");
        config.setWindowedMode(960, 540);
        config.useVsync(false);
        config.setForegroundFPS(120);
        config.setPreferencesConfig(fixture.toString(), com.badlogic.gdx.Files.FileType.Absolute);
        new Lwjgl3Application(new StarterStyleCheck(fixture), config);
    }
}

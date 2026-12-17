package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Focus;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;
import io.github.nikeschuh.rogueknight.ui.FieldJournalView;
import io.github.nikeschuh.rogueknight.ui.ObjectiveTrackerView;
import io.github.nikeschuh.rogueknight.ui.MinimapView;
import io.github.nikeschuh.rogueknight.ui.WorldMapView;
import io.github.nikeschuh.rogueknight.world.MinimapModel;
import io.github.nikeschuh.rogueknight.story.StoryObjectives;
import io.github.nikeschuh.rogueknight.story.CottageInspections;
import io.github.nikeschuh.rogueknight.story.MorningRoutine;
import io.github.nikeschuh.rogueknight.story.WitnessSeals;
import io.github.nikeschuh.rogueknight.ui.DialoguePanel;
import io.github.nikeschuh.rogueknight.dialogue.DialoguePanelState;
import io.github.nikeschuh.rogueknight.cinematic.CutsceneLoader;
import io.github.nikeschuh.rogueknight.cinematic.CutsceneScreen;
import io.github.nikeschuh.rogueknight.world.MapExploration;
import io.github.nikeschuh.rogueknight.world.MapSceneTriggers;
import io.github.nikeschuh.rogueknight.world.SceneTriggerController;
import io.github.nikeschuh.rogueknight.world.SceneTriggerController.Exit;
import io.github.nikeschuh.rogueknight.dialogue.DialogueConversation;
import io.github.nikeschuh.rogueknight.knowledge.FieldJournal;
import io.github.nikeschuh.rogueknight.knowledge.BestiaryCounters;
import io.github.nikeschuh.rogueknight.combat.SolidOcclusion;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;

import java.util.function.BooleanSupplier;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import io.github.nikeschuh.rogueknight.ui.CombatHud;
import io.github.nikeschuh.rogueknight.ui.BossHudModel;
import io.github.nikeschuh.rogueknight.save.AutosaveQueue;
import io.github.nikeschuh.rogueknight.save.SaveNotice;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.ui.SaveSlotMenu;
import io.github.nikeschuh.rogueknight.ui.TitleMenu;
import io.github.nikeschuh.rogueknight.ui.TitleMenuView;
import io.github.nikeschuh.rogueknight.ui.SlotConfirmationView;
import io.github.nikeschuh.rogueknight.ui.PauseMenu;
import io.github.nikeschuh.rogueknight.ui.PauseMenuView;
import io.github.nikeschuh.rogueknight.ui.AbilityLoadoutView;
import io.github.nikeschuh.rogueknight.combat.ability.AbilityLoadout;
import io.github.nikeschuh.rogueknight.combat.ability.StarterRack;
import io.github.nikeschuh.rogueknight.ui.StarterRackMenu;
import io.github.nikeschuh.rogueknight.equipment.inventory.Inventory;
import io.github.nikeschuh.rogueknight.equipment.inventory.InventoryPanel;
import io.github.nikeschuh.rogueknight.equipment.inventory.WorldLoot;
import io.github.nikeschuh.rogueknight.equipment.slots.EquipmentLoadout;
import io.github.nikeschuh.rogueknight.equipment.slots.GearStats;
import io.github.nikeschuh.rogueknight.ui.VolumeOptionsView;
import io.github.nikeschuh.rogueknight.ui.DisplayOptionsView;
import io.github.nikeschuh.rogueknight.ui.ControlsView;
import io.github.nikeschuh.rogueknight.ui.AccessibilityView;
import io.github.nikeschuh.rogueknight.access.AccessOptions;
import io.github.nikeschuh.rogueknight.access.CameraShake;
import io.github.nikeschuh.rogueknight.access.SoundCaption;
import java.util.function.DoubleSupplier;
import io.github.nikeschuh.rogueknight.display.DisplayOptions;
import java.util.function.IntSupplier;
import io.github.nikeschuh.rogueknight.audio.VolumeOptions;
import java.util.function.Supplier;
import java.util.HashMap;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.Clip;
import io.github.nikeschuh.rogueknight.simulation.WalkDirection;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.assets.ActorSpriteSet.Sprite;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.audio.AudioBuses.Bus;
import io.github.nikeschuh.rogueknight.audio.AudioProbe;
import io.github.nikeschuh.rogueknight.audio.CombatSound;
import io.github.nikeschuh.rogueknight.audio.InterfaceCue;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.knowledge.FactReveal;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.combat.BossPhases;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.HealingFlask;
import io.github.nikeschuh.rogueknight.combat.CombatProjectile;
import io.github.nikeschuh.rogueknight.combat.ImpactPush;
import io.github.nikeschuh.rogueknight.combat.DerivedCombatStats;
import io.github.nikeschuh.rogueknight.combat.DefeatLifecycle;
import io.github.nikeschuh.rogueknight.combat.DefeatLifecycle.Disposition;
import io.github.nikeschuh.rogueknight.combat.Faction;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception;
import io.github.nikeschuh.rogueknight.combat.EnemyPerception.Point;
import io.github.nikeschuh.rogueknight.combat.AttackState;
import io.github.nikeschuh.rogueknight.combat.DamageFormula;
import io.github.nikeschuh.rogueknight.combat.HitDetection;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Attacker;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.combat.HitDetection.Target;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

import java.util.List;
import java.util.IdentityHashMap;
import java.util.ArrayList;
import java.util.Map;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;
import io.github.nikeschuh.rogueknight.simulation.PlaySimulation;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.EncounterSpawns;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

/** Temporary screen content; every visit owns its own graphics resources. */
public final class ScaffoldScreen extends ScreenAdapter {
    private final Route route;
    private final boolean logLifecycle;
    private final GameAssets assets;
    private PlaySimulation play;
    private MapExploration exploration;
    private MinimapModel minimap;
    private WorldMapView worldMap;
    private final long runSeed;
    private final PlayDebugView debug;
    private final AudioProbe audioProbe;
    private final boolean halfSpeed;
    private final Supplier<List<SaveSlots.Summary>> slotRows;
    private final TitleMenu titleMenu;
    private final BooleanSupplier interfaceSound;
    private final Supplier<SaveNotice> saveNotice;
    private final SaveSnapshot startingSave;
    private RunProgress runProgress;
    private final FieldJournalView journalView = new FieldJournalView();
    private StarterRackMenu starterRack;
    private InventoryPanel inventoryPanel;
    private List<FieldJournal.Entry> journalEntries = List.of();
    private final Map<Long, ContentId> encounterTypes = new HashMap<>();
    private final Map<Long, ContentId> encounterFlags = new HashMap<>();
    private boolean wasWalking;
    private final SlottedCombat slottedCombat;
    private final CombatArtPreview combatArtPreview = new CombatArtPreview();
    private final WorldDecorations worldDecorations = new WorldDecorations();
    private int auditioned;
    private boolean debugVisible;
    private long completedRoomTicks;
    private long lastTickNanos;
    private RoomTravel travel;
    private RoomTravel.Arrival pendingArrival;
    private final WorldViewport worldView = new WorldViewport();
    // Impulses are presentation-only: input and persistent discoveries use the settled view.
    private final WorldViewport steadyWorldView = new WorldViewport();
    private WorldFramebuffer worldFramebuffer;
    private WorldEffects worldEffects;
    private final ActionInput input;
    private final PauseMenu pauseMenu;
    private final VolumeOptions volumeOptions;
    private final DisplayOptions displayOptions;
    private final IntSupplier displaySelection;
    private final IntSupplier controlSelection;
    private final AccessOptions access;
    private final IntSupplier accessSelection;
    private final DoubleSupplier accessPreview;
    private final CameraShake shake = new CameraShake();
    private final SoundCaption captions = new SoundCaption();
    private final Supplier<String> controlNotice;
    private final Supplier<String> pauseError;
    private long lastFrameNanos;
    private String lastAction = "";
    private String pendingDiscovery;
    private String pendingWitness;
    private DialoguePanelState dialoguePanel;
    private DialogueConversation dialogue;
    private final SceneTriggerController scenes = new SceneTriggerController();
    private SceneTriggerController.Lease sceneLease;
    private CutsceneScreen mapCutscene;
    private boolean mapCutsceneFinished;
    private boolean sceneInputPaused;
    private OrthogonalTiledMapRenderer mapRenderer;
    private RoomDepthRenderer depthRenderer;
    private RowanAnimator rowan;
    private CombatAttributes attributes;
    private CombatResources resources;
    private final GearStats gearStats = new GearStats();
    private HealingFlask flask;
    private boolean flaskQueued;
    private static final Source HUD_TEST_STATS = new Source(SourceKind.EQUIPMENT, new ContentId("rogueknight:dev/hud-stats"));
    private boolean hudStatsQueued;
    private SaveSnapshot.Shrine requestedShrine;
    private Texture highlightPixel;
    private Texture combatPixel;
    private TextureRegion combatRegion;
    private List<Bounds> meleeWalls = List.of();
    private List<Target> sparringTargets = List.of();
    private final Map<RoomMap, List<Target>> roomTargets = new IdentityHashMap<>();
    private final Map<RoomMap, TrainingCourtyard> practiceRooms = new IdentityHashMap<>();
    private TrainingCourtyard training;
    private EnemyPerception scout;
    private EnemyPerception.Sample scoutSample;
    private NavigationPreview navPreview;
    private EnemyCombatant enemyPreview;
    private boolean bossStrikeQueued;
    private boolean bossCleared;
    private boolean encounterActive;
    private static final ContentId ASHWICK_BOSS_CLEAR = new ContentId("rogueknight:flag/ashwick-preview-boss-cleared");
    private final List<EnemyCombatant> encounterEnemies = new ArrayList<>();
    private ProjectilePreview projectilePreview;
    private Direction pendingProjectile;
    private FloorZonePreview floorZone;
    private boolean floorZoneQueued;
    private final DefeatLifecycle defeats = new DefeatLifecycle();
    private boolean testStrikeQueued;
    private InteractionTargeting.Target selectedTarget;
    private ActionInput.Aim lastAim;
    private boolean mouseFacing;
    private double facingX;
    private double facingY = -1;
    private boolean loggedPreview;
    private double backdropMs;
    private SpriteBatch batch;
    private BitmapFont font;
    private BitmapFont impactFont;
    private final HitFeedback hitFeedback = new HitFeedback();
    private final ImpactPush rowanPush = new ImpactPush();
    private boolean showDamageNumbers;
    private CombatHud hud;

    public ScaffoldScreen(Route route, boolean logLifecycle, GameAssets assets, ActionInput input, PauseMenu pauseMenu, VolumeOptions volumeOptions, DisplayOptions displayOptions, IntSupplier displaySelection, IntSupplier controlSelection, Supplier<String> controlNotice, AccessOptions access, IntSupplier accessSelection, DoubleSupplier accessPreview, Supplier<String> pauseError, long runSeed, PlayDebugView debug, AudioProbe audioProbe, boolean halfSpeed,
                          Supplier<List<SaveSlots.Summary>> slotRows, TitleMenu titleMenu, BooleanSupplier interfaceSound,
                          Supplier<SaveNotice> saveNotice, SaveSnapshot startingSave) {
        this.route = route;
        this.logLifecycle = logLifecycle;
        this.assets = assets;
        this.input = input;
        this.pauseMenu = pauseMenu;
        this.volumeOptions = volumeOptions;
        this.displayOptions = displayOptions;
        this.displaySelection = displaySelection;
        this.controlSelection = controlSelection;
        this.access = access;
        this.accessSelection = accessSelection;
        this.accessPreview = accessPreview;
        this.controlNotice = controlNotice;
        this.pauseError = pauseError;
        this.runSeed = runSeed;
        this.debug = debug;
        this.audioProbe = audioProbe;
        this.slottedCombat = new SlottedCombat(audioProbe.abilityAudio(), halfSpeed);
        this.halfSpeed = halfSpeed;
        this.slotRows = slotRows;
        this.titleMenu = titleMenu;
        this.interfaceSound = interfaceSound;
        this.saveNotice = saveNotice;
        this.startingSave = startingSave;

    }

    @Override
    public void show() {
        batch = new SpriteBatch();
        font = new BitmapFont();
        if (route == Route.PLAY) {
            worldFramebuffer = new WorldFramebuffer();
            worldEffects = new WorldEffects(debug != null && debug.failWorldShaderCompilation());
            var initial = startingSave == null
                ? SaveSlots.newRun(runSeed, RoomTravel.ENTRY, assets.room().player().x(), assets.room().player().y())
                : startingSave;
            runProgress = new RunProgress(initial);
            var savedPlayer = initial.player();
            travel = new RoomTravel(assets.rooms(), savedPlayer.roomId(), option -> runProgress.outcomes().test(option));
            attributes = new CombatAttributes(savedPlayer.baseAttributes());
            resources = gearStats.restore(runProgress.inventory(), attributes, savedPlayer);
            flask = HealingFlask.starter();
            flask.restoreCharges(savedPlayer.flaskCharges());
            rowan = assets.rowan().newAnimator(resources);
            loadRoom(new RoomMap.Spawn((float) savedPlayer.x(), (float) savedPlayer.y()));
            rowan.restoreFacing(savedPlayer.facing());
            if (resources.health().current() == 0) rowan.request(Clip.FALL);
            highlightPixel = makePixel(0xffd480ff);
            combatPixel = makePixel(0xffffffff);
            combatRegion = new TextureRegion(combatPixel);
            hud = new CombatHud(assets.uiSkin(), batch, combatRegion, input.bindings());
            WitnessSeals.CAMPAIGN.awardForCommitments(runProgress).forEach(rule -> witnessEarned(rule.name()));
            impactFont = new BitmapFont();
            impactFont.getData().setScale(.72f);
            showDamageNumbers = Gdx.app.getPreferences("rogueknight-ui").getBoolean("damage-numbers", true);
            if (logLifecycle) {
                verifyDoorway(assets.room());
                verifyCollisions(assets.room());
                depthRenderer.verifyArch(assets.rowan().sprite(rowan.pose()));
                verifyInteractionTurn(assets.room());
                verifyRoomTravel();
                Gdx.app.log("Room", "Verified Ashwick arch order and fade on the north and south sides.");
            }
        }
        lastFrameNanos = System.nanoTime();
    }

    @Override
    public void resize(int width, int height) {
        resizeWorld(width, height);
        if (hud != null) hud.resize(width, height);
    }

    private void resizeWorld(int width, int height) {
        int backWidth = Gdx.graphics.getBackBufferWidth(), backHeight = Gdx.graphics.getBackBufferHeight();
        worldView.resize(width, height, backWidth, backHeight);
        steadyWorldView.resize(width, height, backWidth, backHeight);
    }

    @Override
    public void pause() {
        slottedCombat.interrupt();
        shake.clear();
        if (mapCutscene != null) {
            mapCutscene.pause();
            sceneInputPaused = true;
        }
        // Release optional GL state while the context is still live. The first
        // frame after resume rebuilds it or falls back again on the current GPU.
        if (worldEffects != null) worldEffects.dispose();
    }

    @Override
    public void resume() {
        lastFrameNanos = System.nanoTime();
    }

    @Override
    public void hide() {
        slottedCombat.interrupt();
        starterRack = null;
        inventoryPanel = null;
        worldMap = null;
        cancelMapScene();
        shake.clear();
    }

    @Override
    public void render(float delta) {
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        if (width <= 0 || height <= 0) return;
        if (mapCutscene != null && renderMapCutscene(delta)) return;
        if (route != Route.BOOT) assets.setTextScale(access.textScale());
        HdpiUtils.glViewport(0, 0, width, height);
        boolean mapOwnedFrame = worldMap != null;
        if (mapOwnedFrame && renderWorldMap(width, height, delta)) return;
        if (play != null) {
            resizeWorld(width, height);
            debugVisible = debug != null && debug.frame(input.active() && input.focus() == Focus.GAMEPLAY);
            if (!mapOwnedFrame) advancePlay();
            if (mapCutscene != null) return; // Newly acquired. Ignore opening-frame raw cinematic keys.
            ScreenUtils.clear(0, 0, 0, 1);
            drawWorld(delta);
        } else {
            ScreenUtils.clear(0.10f, 0.075f, 0.065f, 1f);
        }
        batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
        var title = switch (route) {
            case BOOT -> "Rogueknight is starting";
            case TITLE -> "Rogueknight";
            case PLAY -> "Rogueknight | " + travel.room().title();
        };
        var hint = switch (route) {
            case BOOT -> "Loading assets: " + assets.percentLoaded() + "%";
            case TITLE -> assets.room() == null ? "Room unavailable   |   Esc to exit" : "Esc to exit";
            case PLAY -> "";
        };
        batch.begin();
        if (route == Route.TITLE && !slotRows.get().isEmpty() && assets.failureReport() == null && assets.room() != null) {
            var backdrop = assets.titleBackdrop();
            backdropMs = (backdropMs + Math.max(0, delta) * 1000.0) % backdrop.loopMs();
            backdrop.draw(batch, width, height, backdropMs);
            if (titleMenu.page() == TitleMenu.Page.MAIN || titleMenu.page() == TitleMenu.Page.OPTIONS) {
                TitleMenuView.draw(batch, assets.uiSkin(), width, height, titleMenu, slotRows.get(), saveNotice.get(),
                    Gdx.app.getPreferences("rogueknight-ui").getBoolean("damage-numbers", true),
                    interfaceSound.getAsBoolean());
            } else if (titleMenu.page() == TitleMenu.Page.AUDIO) {
                VolumeOptionsView.draw(batch, assets.uiSkin(), width, height, volumeOptions);
            } else if (titleMenu.page() == TitleMenu.Page.DISPLAY) {
                DisplayOptionsView.draw(batch, assets.uiSkin(), width, height, displayOptions, displaySelection.getAsInt());
            } else if (titleMenu.page() == TitleMenu.Page.CONTROLS) {
                ControlsView.draw(batch, assets.uiSkin(), width, height, input.bindings(), controlSelection.getAsInt(),
                    input.capturingKey(), controlNotice.get());
            } else if (titleMenu.page() == TitleMenu.Page.ACCESSIBILITY) {
                AccessibilityView.draw(batch, assets.uiSkin(), width, height, access, accessSelection.getAsInt(), accessPreview.getAsDouble());
            } else {
                SaveSlotMenu.draw(batch, assets.uiSkin(), assets, width, height, slotRows.get(),
                    titleMenu.selected() + 1, titleMenu.page() == TitleMenu.Page.NEW_GAME, saveNotice.get());
                if (titleMenu.confirmation() != null) {
                    SlotConfirmationView.draw(batch, assets.uiSkin(), width, height, titleMenu.confirmation());
                }
            }
        } else if (play == null) {
            font.draw(batch, title, 28, height - 28);
            font.draw(batch, hint, 28, height - 55);
            var report = assets.failureReport();
            if (report != null) font.draw(batch, report, 28, height - 79);
            if (assets.roomReport() != null) font.draw(batch, assets.roomReport(), 28, height - 174);
            if (route == Route.TITLE) {
                batch.draw(assets.preview(), 28, height - 160, 64, 64);
                font.draw(batch, assets.previewLabel(), 104, height - 110);

            }
        } else {
            font.draw(batch, travel.room().title(), 0, height - 28, width - 18, Align.right, false);
        }
        if (play != null) {
            var mouse = input.aim().flatMap(aim -> worldView.unproject(aim.screenX(), aim.screenY()));
            String coordinates = mouse.map(p -> "Mouse world: " + Math.round(p.x()) + ", " + Math.round(p.y()))
                .orElse("Mouse outside world");
            font.draw(batch, coordinates, 28, height - 177);
            if (!lastAction.isEmpty()) font.draw(batch, "Input: " + lastAction, 28, height - 199);
            if (debug != null) {
                String poise = rowan.stunned() ? "Stunned" : rowan.staggerGrace() ? "Stagger grace"
                    : rowan.staggerBuildup() > 0 ? "Stagger buildup: " + (int) rowan.staggerBuildup() + "/20" : "";
                if (!poise.isEmpty()) font.draw(batch, poise, width - 190, height - 90);
                if (defeats.kills(1) > 0) font.draw(batch, "Kills: " + defeats.kills(1), width - 190, height - 110);
            }
            if (training != null) training.hud(batch, font, combatPixel, width, height - MinimapView.TRAINING_HUD_SHIFT);
            if (debugVisible && scoutSample != null) {
                String sense = switch (scoutSample.signal()) {
                    case SIGHT -> "Sight";
                    case HEARING -> "Hearing";
                    case NONE -> "No contact";
                    case RETURN_HOME -> "Returning home";
                };
                font.draw(batch, "Scout: " + sense, 28, height - 307);
            }
            if (navPreview != null) font.draw(batch, navPreview.status(), 28, height - 327);
            if (debugVisible && enemyPreview != null && !bossCleared) font.draw(batch, enemyPreview.status(), 28, height - 348);
            if (bossCleared) font.draw(batch, "Boss encounter cleared", 28, height - 368);

            if (debugVisible && !encounterEnemies.isEmpty()) {
                font.draw(batch, "Encounter: " + String.join(", ", encounterEnemies.stream()
                    .map(EnemyCombatant::name).toList()), 28, height - 348);
            }
            if (input.active() && input.focus() == Focus.GAMEPLAY) {
                ObjectiveTrackerView.ribbon(batch, assets.uiSkin(), width, height, StoryObjectives.main(runProgress, travel.currentRoom()));
                MinimapView.draw(batch, combatPixel, minimap, this::mapExitAvailable, width, height,
                    play.drawX(), play.drawY(), rowan.pose().facing());
            }
            if (debugVisible) debug.hud(batch, font, height, travel.currentRoom().toString(), runSeed,
                completedRoomTicks + play.ticks(), lastTickNanos);
        }
        batch.end();
        if (hud != null) {
            boolean hudActive = input.active() && input.focus() == Focus.GAMEPLAY;
            hud.draw(delta, resources, rowan, flask,
                selectedTarget == null || !hudActive ? null : travel.propAvailable(selectedTarget.id())
                    ? selectedTarget.prompt() : travel.room().barredPrompt(selectedTarget.id()),
                hudActive, bossHud(hudActive), access.textScale(),
                access.soundCues() && hudActive ? captions.read(play.ticks()) : null);
            if (hudActive) {
                HdpiUtils.glViewport(0, 0, width, height);
                batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
                batch.begin();
                AbilityLoadoutView.quickBar(batch, assets.uiSkin(), width, runProgress.loadout(), input.bindings(), assets.abilityIcons());
                batch.end();
            }
            if (input.focus() == Focus.JOURNAL) {
                HdpiUtils.glViewport(0, 0, width, height);
                batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
                batch.begin();
                journalView.draw(batch, assets.uiSkin(), width, height, journalEntries, StoryObjectives.view(runProgress, travel.currentRoom()),
                    WitnessSeals.CAMPAIGN.endingEvidence(runProgress).size(), WitnessSeals.CAMPAIGN.regionCount(), input.bindings().label(Control.JOURNAL));
                batch.end();
            } else if (dialoguePanel != null && !pauseMenu.open()) {
                HdpiUtils.glViewport(0, 0, width, height);
                batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
                batch.begin();
                DialoguePanel.draw(batch, assets.uiSkin(), combatPixel, width, height, dialoguePanel, access.charsPerSecond());
                batch.end();
            } else if (pauseMenu.open()) {
                HdpiUtils.glViewport(0, 0, width, height);
                batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
                batch.begin();
                if (pauseMenu.page() == PauseMenu.Page.LOADOUT) {
                    AbilityLoadoutView.menu(batch, assets.uiSkin(), combatPixel, width, height, runProgress.loadout(),
                        input.bindings(), assets.abilityIcons(), pauseMenu.selected(), pauseError.get());
                } else PauseMenuView.draw(batch, assets.uiSkin(), combatPixel, width, height, pauseMenu,
                    resumeShrineLabel(), showDamageNumbers, interfaceSound.getAsBoolean(), pauseError.get(), volumeOptions, displayOptions, displaySelection.getAsInt(), input, controlSelection.getAsInt(), controlNotice.get(),
                    access, accessSelection.getAsInt(), accessPreview.getAsDouble());
                batch.end();
            } else if (inventoryPanel != null) {
                HdpiUtils.glViewport(0, 0, width, height);
                batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
                batch.begin();
                inventoryPanel.draw(batch, assets.uiSkin(), combatPixel, width, height, runProgress.inventory());
                batch.end();
            } else if (starterRack != null) {
                HdpiUtils.glViewport(0, 0, width, height);
                batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
                batch.begin();
                starterRack.draw(batch, assets.uiSkin(), combatPixel, width, height, runProgress.loadout(),
                    input.bindings(), assets.abilityIcons());
                batch.end();
            }
        }
        if (play != null && CottageInspections.departureConfirmed(travel.currentRoom(), runProgress)) {
            var checkpoint = CottageInspections.ASHWICK_CHECKPOINT;
            runProgress.activateShrine(checkpoint);
            pendingArrival = travel.respawn(checkpoint);
            runProgress.visitStoryRoom(pendingArrival.room());
        }
        if (pendingArrival != null) {
            loadRoom(pendingArrival.spawn());
            pendingArrival = null;
        }
        if (logLifecycle && route == Route.TITLE && !loggedPreview) {
            loggedPreview = true;
            Gdx.app.log("Assets", "Rendered " + assets.previewLabel());
        }
    }

    private BossHudModel bossHud(boolean allowTarget) {
        if (enemyPreview == null || pendingArrival != null || bossCleared || rowan.fallenOrFalling()) return null;
        var target = enemyPreview.target();
        var aim = !allowTarget ? null : input.aim()
            .flatMap(a -> worldView.unproject(a.screenX(), a.screenY())).orElse(null);
        return BossHudModel.visible(enemyPreview.name(), target.health().current(), target.health().capacity(),
            true, target.hurtbox(), worldView, aim);
    }

    public boolean worldMapOpen() { return worldMap != null; }

    public void openWorldMap() {
        if (worldMap != null || minimap == null || play == null || !input.active()) return;
        if (input.focus() == Focus.GAMEPLAY && rowan.fallenOrFalling()) return;
        worldMap = new WorldMapView(minimap.width(), minimap.height(), (float) play.x(), (float) play.y());
        stopFootsteps("world map");
        if (rowan.interruptTransient()) lastAction = "";
        slottedCombat.interrupt();
        shake.clear();
        input.focus(Focus.WORLD_MAP);
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private boolean renderWorldMap(int width, int height, float delta) {
        lastFrameNanos = System.nanoTime();
        float px = (float) play.x(), py = (float) play.y();
        if (worldMap.update(input, width, height, delta, px, py)) {
            worldMap = null;
            input.focus(pauseMenu.open() ? Focus.MENU : playFocus());
            audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
            // Render the restored surface without advancing gameplay on this frame.
            return false;
        }
        ScreenUtils.clear(0, 0, 0, 1);
        batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
        batch.begin();
        worldMap.draw(batch, assets.uiSkin(), combatPixel, minimap, this::mapExitAvailable,
            width, height, travel.room().title(), px, py, rowan.pose().facing(), input);
        batch.end();
        return true;
    }

    private void advancePlay() {
        long now = System.nanoTime();
        long elapsed = (now - lastFrameNanos) / (halfSpeed ? 2 : 1);
        lastFrameNanos = now;
        if (pauseMenu.open() || !input.active()) {
            stopFootsteps("paused");
            if (rowan.interruptTransient()) lastAction = "";
            slottedCombat.interrupt();
            testStrikeQueued = false;
            pendingProjectile = null;
            floorZoneQueued = false;
            bossStrikeQueued = false;
            flaskQueued = false;
            requestedShrine = null;
            hudStatsQueued = false;
            return;
        }
        if (dialoguePanel != null) {
            stopFootsteps("dialogue");
            slottedCombat.interrupt();
            updateDialogue();
            if (dialoguePanel != null) dialoguePanel.advance(Math.min(.1, elapsed / 1_000_000_000.0));
            return;
        }
        if (starterRack != null) {
            var update = starterRack.update(input, Gdx.graphics.getWidth(), Gdx.graphics.getHeight(),
                runProgress.loadout(), runProgress::assignLoadout);
            if (update != StarterRackMenu.Update.OPEN) {
                starterRack = null;
                input.focus(Focus.GAMEPLAY);
                audioProbe.interfaceCue(update == StarterRackMenu.Update.EQUIPPED ? InterfaceCue.SELECT : InterfaceCue.CANCEL,
                    halfSpeed);
                if (update == StarterRackMenu.Update.EQUIPPED) hud.showNotice("Practice loadout updated", true);
            }
            return;
        }
        if (inventoryPanel != null) {
            var point = new Inventory.Placement(travel.currentRoom(), play.x(), play.y());
            var result = inventoryPanel.update(input, Gdx.graphics.getWidth(), Gdx.graphics.getHeight(),
                runProgress.inventory(), point, EquipmentLoadout.intrinsic(attributes));
            if (result == InventoryPanel.Result.CLOSE) {
                inventoryPanel = null;
                input.focus(Focus.GAMEPLAY);
                audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
            } else if (result == InventoryPanel.Result.CHANGED) {
                gearStats.rebuild(runProgress.inventory(), attributes, resources);
                audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            } else if (result == InventoryPanel.Result.BLOCKED) failedAction();
            return;
        }
        if (!rowan.fallenOrFalling() && input.takePress(Action.INVENTORY)) {
            stopFootsteps("inventory");
            slottedCombat.interrupt();
            rowan.interruptTransient();
            inventoryPanel = new InventoryPanel();
            input.focus(Focus.INVENTORY);
            audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            return;
        }
        if (input.focus() == Focus.JOURNAL) {
            stopFootsteps("journal");
            if (!journalView.update(input, journalEntries, Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), entry -> {
                if (runProgress.readEntry(entry.id())) refreshJournal();
            })) {
                input.focus(Focus.GAMEPLAY);
                audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
            }
            return;
        }
        if (!rowan.fallenOrFalling() && input.takePress(Action.JOURNAL)) {
            stopFootsteps("journal");
            slottedCombat.interrupt();
            rowan.interruptTransient();
            journalView.reset();
            refreshJournal();
            input.focus(Focus.JOURNAL);
            audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            return;
        }
        if (input.focus() == Focus.GAMEPLAY && !rowan.fallenOrFalling() && pollMapScene()) return;
        if (debug != null) {
            combatArtPreview.start(debug.combatArtPreview(), rowan.pose().facing(), assets.combatArt());
            if (debug.audioProbe()) {
                var bus = Bus.values()[auditioned++ % Bus.values().length];
                lastAction = audioProbe.play(bus) >= 0 ? "Audio cue: " + bus : "Audio unavailable: " + bus;
            }
            testStrikeQueued |= debug.testStrike();
            floorZoneQueued |= debug.floorZonePreview();
            bossStrikeQueued |= debug.bossStrike();
            hudStatsQueued |= debug.hudStatsPreview();
            if (debug.projectilePreview()) {
                var cursor = cursorBearing();
                pendingProjectile = cursor != null ? cursor : rowan.pose().facing().direction();
            }
            if (travel.currentRoom().equals(RoomTravel.ENTRY)) {
                if (debug.navigationPreview()) navPreview = new NavigationPreview(travel.room());
                if (debug.enemyCombatPreview() && enemyPreview == null && !bossCleared) {
                    enemyPreview = new EnemyCombatant(travel.room());
                }
            }
            switch (debug.actorPreview()) {
                case STAGGER -> rowan.request(Clip.STAGGER);
                case FALL -> rowan.request(Clip.FALL);
                case RESET -> {
                    if (resources.health().current() > 0) {
                        rowan.interrupt();
                        lastAction = "";
                    }
                }
                case NONE -> {}
            }
        }
        if (input.takePress(Action.TOGGLE_DAMAGE_NUMBERS)) {
            showDamageNumbers = !showDamageNumbers;
            var prefs = Gdx.app.getPreferences("rogueknight-ui");
            prefs.putBoolean("damage-numbers", showDamageNumbers);
            prefs.flush();
            lastAction = "Damage numbers " + (showDamageNumbers ? "on" : "off");
        }
        var requests = java.util.EnumSet.noneOf(Action.class);
        if (input.takePress(Action.HEAL)) requests.add(Action.HEAL);
        if (input.takePress(Action.DODGE)) requests.add(Action.DODGE);
        if (input.takePress(Action.ATTACK)) requests.add(Action.ATTACK);
        for (int i = 0; i < AbilityLoadout.SIZE; i++) {
            if (input.takePress(AbilityLoadout.QUICK_KEYS.get(i).action)) {
                var slot = AbilityLoadout.QUICK_KEYS.get(i).action;
                var ability = runProgress.loadout().at(i);
                var action = ability.action();
                if (action == null) failedAction();
                else if (action == Action.LONG_BOW || action == Action.SACRED_BOLT || action == Action.SPRING_SNARE) {
                    if (rowan.pose().clip() != Clip.IDLE && rowan.pose().clip() != Clip.TRAVEL
                        || !slottedCombat.start(ability, slot, playerPoint(), snareGround(), quickAim(),
                            roomBounds(), meleeWalls, resources, assets.combatArt())) failedAction();
                    else combatArtPreview.clear();
                } else requests.add(action);
            }
        }
        flaskQueued |= requests.contains(Action.HEAL);
        if (requests.contains(Action.DODGE)) {
            if (rowan.request(Clip.DODGE)) slottedCombat.interrupt();
            else failedAction();
        }
        if (requests.contains(Action.ATTACK) && (slottedCombat.acting() || !rowan.requestSlash(cursorBearing()))) failedAction();
        boolean locked = rowan.fallenOrFalling() || slottedCombat.acting();
        int walkX = locked ? 0 : input.walkX();
        int walkY = locked ? 0 : input.walkY();
        if (debugVisible) play.advanceMeasured(elapsed, walkX, walkY, nanos -> lastTickNanos = nanos);
        else play.advance(elapsed, walkX, walkY);
        if (resources.health().current() == 0 && rowan.finishedFall()) respawnAtShrine();
        else if (input.focus() == Focus.GAMEPLAY && !rowan.fallenOrFalling()) pollMapScene();
    }

    public void returnToShrine() {
        cancelMapScene();
        dialoguePanel = null;
        dialogue = null;
        respawnAtShrine();
    }

    private void respawnAtShrine() {
        var arrival = travel.respawn(runProgress.shrine());
        defeats.resetAttempt();
        roomTargets.clear();
        practiceRooms.clear();
        pendingArrival = null;
        resources.restoreAtShrine();
        flask.restoreCharges(flask.capacity());
        loadRoom(arrival.spawn());
        rowan.restoreFacing(ActorFacing.SOUTH);
        facingX = 0;
        facingY = -1;
        mouseFacing = false;
        lastAim = input.aim().orElse(null);
        input.suppressUntilRelease();
        hud.showNotice("Returned to the shrine", true);
        Gdx.app.log("Shrine", "Returned to " + arrival.room() + " at " + arrival.spawn());
    }

    private Direction cursorBearing() {
        var world = input.aim().flatMap(aim -> steadyWorldView.unproject(aim.screenX(), aim.screenY())).orElse(null);
        if (world == null) return null;
        double dx = world.x() - play.x();
        double dy = world.y() - play.y();
        return Math.hypot(dx, dy) < 1 ? null : new Direction(dx, dy);
    }

    private void failedAction() { audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed); }

    private void stopFootsteps(String reason) {
        audioProbe.stopFootsteps();
        if (wasWalking && halfSpeed) Gdx.app.log("Footsteps", "stopped " + reason
            + " tick=" + play.ticks() + " ns=" + System.nanoTime());
        wasWalking = false;
    }

    private void observeExploration(double x, double y) {
        var newLandmarks = exploration.observe(x, y);
        if (!newLandmarks.isEmpty()) {
            pendingDiscovery = String.join(", ", newLandmarks.stream().map(MapExploration.Landmark::label).toList());
            if (hud != null) hud.showNotice("Discovered: " + pendingDiscovery, true);
        }
    }

    private void stepRowan(WalkDirection direction, boolean moved) {
        observeExploration(play.x(), play.y());
        audioProbe.spatialStep(play.ticks(), playerPoint());
        hitFeedback.step(play.ticks());
        flask.step();
        defeats.step();
        if (navPreview != null) navPreview.step();
        if (hudStatsQueued) {
            hudStatsQueued = false;
            if (attributes.remove(HUD_TEST_STATS)) lastAction = "HUD test stats removed";
            else {
                attributes.put(HUD_TEST_STATS, Map.of(Attribute.VITALITY, 4, Attribute.FAITH, 5));
                lastAction = "HUD test stats equipped";
            }
            runProgress.inventory().syncEquipmentBonuses(attributes);
        }
        resources.syncCapacity(DerivedCombatStats.from(attributes.effective()));
        var events = rowan.step(direction, play.walked());
        if (play.walked() || rowan.pose().clip() != Clip.IDLE) combatArtPreview.clear();
        else if (debug != null) combatArtPreview.tick(assets.combatArt());
        boolean walking = play.walked() && rowan.pose().clip() == Clip.TRAVEL;
        if (walking) {
            wasWalking = true;
            if (rowan.footfall()) {
                if (access.fullWorldEffects()) worldDecorations.footfall(play.x(), play.y(), play.ticks());
                var surface = travel.room().surfaceAt(play.x(), play.y());
                if (surface != null && audioProbe.footstep(surface, 1, playerPoint()) && halfSpeed) {
                    Gdx.app.log("Footsteps", surface + " frame=" + rowan.pose().index()
                        + " tick=" + play.ticks() + " ns=" + System.nanoTime());
                }
            }
        } else {
            stopFootsteps(!moved && direction != WalkDirection.IDLE ? "blocked" : "not walking");
        }
        if (scout != null) {
            boolean noisy = moved || rowan.pose().clip() == Clip.SLASH || rowan.pose().clip() == Clip.DODGE;
            scoutSample = scout.sample(scout.home(), new Point(play.x(), play.y()), noisy, meleeWalls);
        }
        if (events.started() != null) {
            if (halfSpeed) Gdx.app.log("Combat timing", events.started() + " start tick=" + play.ticks() + " ns=" + System.nanoTime());
            lastAction = switch (events.started()) {
                case SLASH -> "Sword wind-up";
                case DODGE -> "Dodge";
                case STAGGER -> "Stagger";
                case FALL -> "Fall";
                default -> throw new IllegalStateException("Unexpected action " + events.started());
            };
        }
        if (events.contact() != null) lastAction = "Blade contact";
        for (var cue : CombatSound.action(events)) playCombatSound(cue, 1L, playerPoint());
        if (!sparringTargets.isEmpty() || training != null || enemyPreview != null || !encounterEnemies.isEmpty()) {
            rowan.activeSwordArc(play.x(), play.y()).ifPresent(arc -> {
                var attacker = new Attacker(1, Faction.PLAYER, attributes.effective());
                var hits = rowan.resolveSwordArc(attacker, arc, meleeWalls, sparringTargets);
                if (!hits.isEmpty()) lastAction = "Sword hit: " + hits.get(0).healthLost();
                for (var hit : hits) {
                    registerOutgoing(hit, sparringTargets, playerPoint());
                    observeEnemyDefeat(attacker.id(), hit);
                }
                if (enemyPreview != null) {
                    for (var hit : rowan.resolveSwordArc(attacker, arc, meleeWalls, List.of(enemyPreview.target()))) {
                        observeEnemyDefeat(attacker.id(), hit);
                        registerOutgoing(hit, List.of(enemyPreview.target()), playerPoint());
                        lastAction = "Enemy hit: " + hit.healthLost();
                    }
                }
                if (!encounterEnemies.isEmpty()) {
                    var targets = encounterEnemies.stream().map(EnemyCombatant::target).toList();
                    for (var hit : rowan.resolveSwordArc(attacker, arc, meleeWalls, targets)) {
                        observeEnemyDefeat(attacker.id(), hit);
                        registerOutgoing(hit, targets, playerPoint());
                        lastAction = "Encounter enemy hit: " + hit.healthLost();
                    }
                }
                if (training != null) {
                    var dummyHits = rowan.resolveSwordArc(attacker, arc, meleeWalls, List.of(training.dummy().target()));
                    if (!dummyHits.isEmpty()) lastAction = "Practice hit: " + dummyHits.get(0).healthLost();
                    for (var hit : dummyHits) registerOutgoing(hit, List.of(training.dummy().target()), playerPoint());
                }
            });
        }
        if (enemyPreview != null) {
            var enemyHits = enemyPreview.step(new Point(play.x(), play.y()), moved || rowan.dodgeInvulnerable()
                || rowan.pose().clip() == Clip.SLASH, meleeWalls, rowanTarget());
            if (enemyPreview.warningStarted()) {
                audioProbe.bossWarning(enemyPreview.id(), enemyPreview.position());
                captions.show(SoundCaption.Cue.BOSS, enemyPreview.position().x() - play.x(), play.ticks());
            }
            for (var hit : enemyHits) receiveEnemyHit(enemyPreview.id(), hit, "Enemy strike", enemyPreview.attackOrigin());
        }
        for (var enemy : encounterEnemies) {
            var hits = enemy.step(new Point(play.x(), play.y()), moved || rowan.dodgeInvulnerable()
                || rowan.pose().clip() == Clip.SLASH, meleeWalls, rowanTarget());
            for (var hit : hits) receiveEnemyHit(enemy.id(), hit, enemy.name(), enemy.attackOrigin());
            if (enemy.sweepDodged() && BestiaryCounters.recordCleanSweepDodge(runProgress,
                encounterTypes.get(enemy.id()), travel.currentRoom())) {
                pendingDiscovery = enemy.name() + " counter";
                hud.showNotice("Discovered: " + pendingDiscovery, true);
                Gdx.app.log("Knowledge", "Clean sweep dodge: " + enemy.name());
            }
        }
        stepSlottedCombat();
        if (projectilePreview != null) stepProjectile();
        if (floorZoneQueued || floorZone != null) stepFloorZone();
        if (testStrikeQueued) {
            testStrikeQueued = false;
            receivePreviewStrike();
        }
        if (flaskQueued) {
            flaskQueued = false;
            var drink = flask.drink(resources.health());
            if (drink.status() != HealingFlask.Status.HEALED) failedAction();
            lastAction = switch (drink.status()) {
                case HEALED -> "Flask restored " + drink.recovered() + " HP";
                case FULL_HEALTH -> "Already at full health";
                case EMPTY -> "Flask is empty";
                case DOWN -> "Cannot drink while fallen";
                case COOLDOWN -> "Flask cooling down";
            };
        }
        if (bossStrikeQueued) {
            bossStrikeQueued = false;
            if (enemyPreview != null) strikeBossPreview();
        }
        if (enemyPreview != null) {
            for (var event : enemyPreview.drainBossEvents()) {
                if (event instanceof BossPhases.PhaseEntered phase) {
                    lastAction = "Boss entered phase " + phase.phase();
                    Gdx.app.log("Boss", lastAction);
                } else if (event instanceof BossPhases.Cleared) {
                    bossCleared = true;
                    runProgress.clearDungeon(ASHWICK_BOSS_CLEAR);
                    Gdx.app.log("Boss", "Encounter cleared");
                }
            }
        }
        if (encounterActive && encounterEnemies.stream().allMatch(enemy -> defeats.defeated(enemy.id()))) {
            encounterActive = false;
            runProgress.clearDungeon(RunProgress.roomClearFlag(travel.currentRoom()));
        }
        for (var event : defeats.drainEvents()) {
            if (event instanceof DefeatLifecycle.RewardGranted reward && reward.creditedActorId() == 1) {
                lastAction = "Kill credited";
            } else if (event instanceof DefeatLifecycle.Despawned gone) {
                sparringTargets = sparringTargets.stream().filter(target -> target.id() != gone.targetId()).toList();
                if (enemyPreview != null && enemyPreview.id() == gone.targetId()) enemyPreview = null;
                encounterEnemies.removeIf(enemy -> enemy.id() == gone.targetId());
                lastAction = "Target despawned";
            }
        }
        if (events.rejected() != null) {
            failedAction();
            lastAction = switch (events.rejected()) {
                case NOT_ENOUGH_FOCUS -> "Not enough focus";
                case NOT_ENOUGH_STAMINA -> "Not enough stamina";
                case NO_HEALTH -> "No health";
                case PAID -> throw new IllegalStateException("A paid action cannot be rejected");
            };
        }
    }

    private void observeEnemyDefeat(long attacker, HitDetection.Hit hit) {
        var flag = encounterFlags.get(hit.targetId());
        defeats.observe(attacker, hit, Disposition.ENEMY, () -> flag == null || runProgress.claimFlag(flag));
    }

    private void strikeBossPreview() {
        var attack = new AttackState();
        attack.start(new AttackState.Timing(1, 1, 1));
        attack.step();
        var target = enemyPreview.target();
        var attacker = new Attacker(1, Faction.PLAYER, attributes.effective());
        var profile = new DamageFormula.Profile(45, Map.of());
        for (var hit : HitDetection.resolve(attack, attacker, profile, target.hurtbox(), List.of(target))) {
            registerOutgoing(hit, List.of(target), playerPoint());
            observeEnemyDefeat(attacker.id(), hit);
        }
    }

    private void stepFloorZone() {
        var feet = new Point(play.x(), play.y());
        if (floorZoneQueued) {
            floorZoneQueued = false;
            if (floorZone == null) floorZone = new FloorZonePreview(feet);
        }
        var outcome = floorZone.step(feet, rowanTarget());
        if (outcome != null) {
            if (outcome.hit() == null) lastAction = outcome.message();
            else receiveEnemyHit(FloorZonePreview.SOURCE_ID, outcome.hit(), outcome.message(), floorZone.center());
        }
        if (floorZone.expired()) floorZone = null;
    }

    private Direction quickAim() {
        var aim = cursorBearing();
        return aim == null ? rowan.pose().facing().direction() : aim;
    }

    private Bounds roomBounds() {
        var room = travel.room();
        return new Bounds(0, 0, room.width(), room.height());
    }

    private Point snareGround() {
        var cursor = input.aim().flatMap(aim -> steadyWorldView.unproject(aim.screenX(), aim.screenY())).orElse(null);
        double length = cursor == null ? 28 : Math.hypot(cursor.x() - play.x(), cursor.y() - play.y());
        double distance = length < 1 ? 28 : Math.min(60, length);
        var aim = quickAim();
        return new Point(play.x() + aim.x() * distance, play.y() + aim.y() * distance);
    }

    private void stepSlottedCombat() {
        var slot = slottedCombat.heldBowSlot();
        var targets = new ArrayList<>(sparringTargets);
        if (training != null) targets.add(training.dummy().target());
        if (enemyPreview != null) targets.add(enemyPreview.target());
        for (var enemy : encounterEnemies) targets.add(enemy.target());
        slottedCombat.step(slot != null && input.held(slot), !rowan.stunned() && !rowan.fallenOrFalling()
                && rowan.pose().clip() != Clip.DODGE && rowan.pose().clip() != Clip.STAGGER,
            playerPoint(), quickAim(), roomBounds(), meleeWalls, targets,
            new Attacker(1, Faction.PLAYER, attributes.effective()), resources, assets.combatArt(), (hit, from) -> {
                registerOutgoing(hit, targets, from);
                if (training == null || hit.targetId() != training.dummy().target().id()) observeEnemyDefeat(1, hit);
            }, status -> lastAction = status);
    }

    private void stepProjectile() {
        if (pendingProjectile != null) {
            if (access.fullWorldEffects()) worldDecorations.castBurst(play.x(), play.y() + 8, play.ticks());
            projectilePreview.launch(new Point(play.x(), play.y()), pendingProjectile,
                new Attacker(1, Faction.PLAYER, attributes.effective()));
            pendingProjectile = null;
        }
        var targets = new ArrayList<>(sparringTargets);
        if (training != null) targets.add(training.dummy().target());
        if (enemyPreview != null) targets.add(enemyPreview.target());
        for (var enemy : encounterEnemies) targets.add(enemy.target());
        var step = projectilePreview.step(meleeWalls, targets);
        if (step == null) return;
        if (step.status() == CombatProjectile.Status.WALL) lastAction = "Projectile stopped by wall";
        else if (step.hit() != null) {
            lastAction = "Projectile hit: " + step.hit().healthLost();
            registerOutgoing(step.hit(), targets, step.from());
            if (training == null || step.hit().targetId() != training.dummy().target().id()) {
                observeEnemyDefeat(1, step.hit());
            }
        }
    }

    private Target rowanTarget() {
        return new Target(1, Faction.PLAYER, new Bounds(play.x() - 8, play.y() - 5, 16, 10),
            resources.health(), new DamageFormula.Defense(0, Map.of()), rowan::dodgeInvulnerable);
    }

    private void receivePreviewStrike() {
        var attack = new AttackState();
        attack.start(new AttackState.Timing(1, 1, 1));
        attack.step();
        var target = rowanTarget();
        var attacker = new Attacker(99, Faction.ENEMY, CombatAttributes.ROWAN_BASE);
        var hits = HitDetection.resolve(attack, attacker, new DamageFormula.Profile(8, Map.of()), target.hurtbox(), List.of(target));
        if (rowan.dodgeInvulnerable()) lastAction = "Test strike blocked";
        else for (var hit : hits) receiveEnemyHit(attacker.id(), hit, "Test strike", new Point(play.x() + 12, play.y()));
    }

    private void playCombatSound(CombatSound sound, long actor, Point source) {
        boolean played = audioProbe.combat(sound, actor, source);
        var cue = switch (sound) {
            case SWORD -> SoundCaption.Cue.SWING;
            case IMPACT -> SoundCaption.Cue.IMPACT;
            case DODGE -> SoundCaption.Cue.DODGE;
            case HURT -> SoundCaption.Cue.HURT;
        };
        captions.show(cue, source.x() - play.x(), play.ticks());
        if (halfSpeed) Gdx.app.log("Combat timing",
            sound + " tick=" + play.ticks() + " ns=" + System.nanoTime() + " played=" + played);
    }

    private Point playerPoint() { return new Point(play.x(), play.y()); }

    private void registerOutgoing(HitDetection.Hit hit, List<Target> targets, Point source) {
        if (hit.healthLost() <= 0) return;
        for (var target : targets) {
            if (target.id() != hit.targetId()) continue;
            var b = target.hurtbox();
            var struck = new Point(b.left() + b.width() / 2, b.bottom() + b.height() / 2);
            hitFeedback.add(target.id(), struck, hit.healthLost(), play.ticks());
            boolean bossKnockout = hit.defeated() && enemyPreview != null && enemyPreview.id() == target.id();
            shake.kickHeavy(play.ticks(), hit.healthLost(), bossKnockout, struck.x() - source.x(), struck.y() - source.y());
            CombatSound.hit(hit, false).ifPresent(sound -> playCombatSound(sound, target.id(), struck));
            if (enemyPreview != null && enemyPreview.id() == target.id()) enemyPreview.pushFrom(source);
            for (var enemy : encounterEnemies) if (enemy.id() == target.id()) enemy.pushFrom(source);
            return;
        }
    }

    private void receiveEnemyHit(long attackerId, HitDetection.Hit hit, String label, Point source) {
        if (hit.healthLost() > 0) {
            hitFeedback.add(1, playerPoint(), hit.healthLost(), play.ticks());
            shake.kickHeavy(play.ticks(), hit.healthLost(), hit.defeated(), play.x() - source.x(), play.y() - source.y());
            CombatSound.hit(hit, true).ifPresent(sound -> playCombatSound(sound, 1L, playerPoint()));
            if (!hit.defeated()) rowanPush.start(source, playerPoint());
        }
        int hp = resources.health().current();
        if (defeats.observe(attackerId, hit, Disposition.PLAYER)) rowan.request(Clip.FALL);
        else if (hp > 0) {
            int resistance = DerivedCombatStats.from(attributes.effective()).staggerResistancePercent();
            rowan.staggerImpact(hit.healthLost(), resistance);
        }
        lastAction = label + ": " + hp + " HP";
    }

    private void drawWorld(float delta) {
        var bounds = worldView.bounds();
        if (bounds.width() == 0) return;

        var room = travel.room();
        double actorX = play.drawX();
        double actorY = play.drawY();
        var actorSprite = slottedCombat.sprite(assets.combatArt(),
            combatArtPreview.sprite(assets.combatArt(), assets.rowan().sprite(rowan.pose())));
        steadyWorldView.follow(actorX, actorY);
        if (input.focus() != Focus.GAMEPLAY) shake.clear();
        var offset = shake.offset(play.ticks(), access.cameraShake());
        worldView.follow(actorX + offset.x(), actorY + offset.y());
        if (input.active() && input.focus() == Focus.GAMEPLAY && !rowan.fallenOrFalling()) {
            observeVisibleEnemies();
        }
        var lighting = worldEffects.forFrame(access.fullWorldEffects());
        worldFramebuffer.begin();
        try {
            ScreenUtils.clear(0.12f, 0.105f, 0.085f, 1f);
            batch.getProjectionMatrix().setToOrtho2D((float) worldView.left(), (float) worldView.bottom(),
                WorldViewport.WIDTH, WorldViewport.HEIGHT);
            mapRenderer.setView(batch.getProjectionMatrix(), (float) worldView.left(), (float) worldView.bottom(),
                WorldViewport.WIDTH, WorldViewport.HEIGHT);
            mapRenderer.render(room.underActors());
            ShrineView.draw(batch, combatPixel, room.shrines());
            WorldLoot.draw(batch, combatPixel, runProgress.inventory().groundIn(travel.currentRoom()));
            if (RoomTravel.COURTYARD.equals(travel.currentRoom())) {
                room.interactables().stream().filter(prop -> StarterRack.PROP_ID.equals(prop.id())).findFirst()
                    .ifPresent(prop -> StarterRackMenu.drawWorld(batch, combatPixel, prop.bounds()));
            }
            drawSpellWisps(room);
            if (lighting != null) {
                worldDecorations.draw(batch, assets.pixelEffects(), room, play.ticks(), actorX, actorY, access.reducedFlashes());
            }
            OutcomeDoorView.draw(batch, combatPixel, travel);
            room.interactables().stream().filter(prop -> room.witnessRecovery(prop.id()) != null && travel.propAvailable(prop.id()))
                .forEach(prop -> EvidenceView.drawWitnessLantern(batch, combatPixel, prop,
                    WitnessSeals.CAMPAIGN.earned(runProgress, room.witnessRecovery(prop.id()))));
            EvidenceView.draw(batch, combatPixel, room.evidenceMarkers().stream()
                .filter(marker -> travel.propAvailable(marker.id())).toList());
            if (!RoomTravel.COTTAGE.equals(travel.currentRoom())) {
                EvidenceView.drawThreads(batch, combatPixel, room.dialogueMarkers().stream()
                    .filter(marker -> travel.propAvailable(marker.id())).toList());
            }
            slottedCombat.draw(batch, combatPixel, assets.pixelEffects(), lighting != null, access.reducedFlashes());
            if (floorZone != null) floorZone.draw(batch, combatPixel, access.reducedFlashes());
            if (enemyPreview != null) enemyPreview.drawWarning(batch, combatPixel, access.reducedFlashes());
            for (var enemy : encounterEnemies) enemy.drawWarning(batch, combatPixel, access.reducedFlashes());
            CombatPreview.dummies(batch, combatPixel, sparringTargets, id -> flash(id));
            if (navPreview != null) navPreview.draw(batch, combatPixel);
            if (projectilePreview != null) projectilePreview.draw(batch, combatRegion);
            if (enemyPreview != null) enemyPreview.draw(batch, combatPixel, flash(enemyPreview.id()));
            for (var enemy : encounterEnemies) enemy.draw(batch, combatPixel, flash(enemy.id()));
            if (debugVisible && scoutSample != null) CombatPreview.scout(batch, combatPixel, scout.home(), scoutSample.signal());
            if (training != null) training.world(batch, combatPixel, flash(training.dummy().target().id()));
            if (rowan.dodgeInvulnerable()) CombatPreview.dodgeRing(batch, combatPixel, actorX, actorY);
            else if (rowan.stunned()) CombatPreview.stunMarks(batch, combatPixel, actorX, actorY);
            rowan.activeSwordArc(actorX, actorY).ifPresent(arc -> CombatPreview.sweep(batch, combatRegion, arc, meleeWalls));
            RoomDepthRenderer.Companion companion = null;
            var elin = room.spawns().get("elin-bedside");
            if (RoomTravel.COTTAGE.equals(travel.currentRoom()) && elin != null) {
                var face = actorX < elin.x() ? ActorFacing.WEST : ActorFacing.EAST;
                companion = new RoomDepthRenderer.Companion("elin", assets.elin().idle(face, play.ticks()), elin.x(), elin.y());
            }
            depthRenderer.draw(batch, actorSprite, actorX, actorY, delta, flash(1), companion);
            if (RoomTravel.COTTAGE.equals(travel.currentRoom())) {
                room.interactables().stream()
                    .filter(target -> CottageInspections.RIBBON_MARKER.equals(target.id())).findFirst()
                    .ifPresent(marker -> CottageInspections.drawWeddingRibbon(batch, combatPixel, marker));
            }
            if (debugVisible) combatArtPreview.drawAnchors(batch, combatPixel, assets.combatArt(), actorX, actorY);
            updateInteraction(play.x(), play.y());
            if (selectedTarget != null) drawHighlight(selectedTarget.bounds());
            if (debugVisible) debug.world(batch.getProjectionMatrix(), room, depthRenderer.pivots(), actorX, actorY);
            drawHitFeedback();
        } finally {
            worldFramebuffer.end();
        }
        if (lighting != null) drawWorldEffects(lighting, room, actorSprite, actorX, actorY);
        worldFramebuffer.present(batch, bounds, lighting);
    }

    private void drawWorldEffects(WorldLighting lighting, RoomMap room, Sprite actorSprite,
                                  double actorX, double actorY) {
        lighting.ambient(room.ambientLight());
        lighting.render(batch, room.occludedLights(), worldView.left(), worldView.bottom());
        boolean fogEnabled = access.atmosphericFog() && room.fog().density() > 0;
        lighting.renderFog(batch, combatPixel, room.fog(), fogEnabled, worldView.left(), worldView.bottom(),
            room.width(), room.height(), actorX, actorY);
        lighting.renderEmissive(batch, () -> {
            ShrineView.drawEmissive(batch, combatPixel, room.shrines());
            drawWispEmission(room);
            hitFeedback.drawEmissive(batch, combatPixel, play.ticks(), access.reducedFlashes());
        }, () -> {
            if (floorZone != null) floorZone.protectWarning(batch, combatPixel);
            if (enemyPreview != null) protectEnemy(enemyPreview);
            for (var enemy : encounterEnemies) protectEnemy(enemy);
            CombatPreview.dummies(batch, combatPixel, sparringTargets);
            RoomDepthRenderer.protectActor(batch, actorSprite, actorX, actorY);
        }, fogEnabled ? () -> {
            if (floorZone != null) floorZone.protectFog(batch, combatPixel);
            if (enemyPreview != null) enemyPreview.protectFog(batch, combatPixel);
            for (var enemy : encounterEnemies) enemy.protectFog(batch, combatPixel);
        } : null);
    }

    private void protectEnemy(EnemyCombatant enemy) {
        enemy.protectWarning(batch, combatPixel);
        enemy.draw(batch, combatPixel, false);
    }

    private void drawWispEmission(RoomMap room) {
        if (!room.hasSpellWisps()) return;
        batch.begin();
        for (var source : room.lights()) {
            if (!source.spellWisp()) continue;
            float x = source.light().x(), y = source.light().y();
            batch.setColor(.19f, .52f, 1f, .25f);
            batch.draw(combatPixel, x - 5, y - 1, 10, 2);
            batch.draw(combatPixel, x - 1, y - 5, 2, 10);
            batch.setColor(.33f, .75f, 1f, .55f);
            batch.draw(combatPixel, x - 2, y - 2, 4, 4);
        }
        batch.setColor(1, 1, 1, 1);
        batch.end();
    }

    private void drawSpellWisps(RoomMap room) {
        if (!room.hasSpellWisps()) return;
        batch.begin();
        for (var source : room.lights()) {
            if (!source.spellWisp()) continue;
            float x = source.light().x(), y = source.light().y();
            batch.setColor(.30f, .66f, .96f, 1);
            batch.draw(combatPixel, x - 4, y - 1, 8, 2);
            batch.draw(combatPixel, x - 1, y - 4, 2, 8);
            batch.setColor(.70f, .90f, 1, 1);
            batch.draw(combatPixel, x - 2, y - 2, 4, 4);
            batch.setColor(1, 1, 1, 1);
            batch.draw(combatPixel, x - 1, y - 1, 2, 2);
        }
        batch.end();
    }

    private boolean flash(long actor) { return !access.reducedFlashes() && hitFeedback.flashes(actor, play.ticks()); }

    private void drawHitFeedback() {
        if (showDamageNumbers) {
            var cues = new ArrayList<Bounds>();
            if (floorZone != null && floorZone.cueBounds() != null) cues.add(floorZone.cueBounds());
            if (enemyPreview != null && enemyPreview.cueBounds() != null) cues.add(enemyPreview.cueBounds());
            for (var enemy : encounterEnemies) if (enemy.cueBounds() != null) cues.add(enemy.cueBounds());
            hitFeedback.draw(batch, impactFont, play.ticks(),
                new Bounds(worldView.left(), worldView.bottom(), WorldViewport.WIDTH, WorldViewport.HEIGHT), cues);
        }
        if (floorZone != null) floorZone.drawCue(batch, combatPixel);
        if (enemyPreview != null) enemyPreview.drawCue(batch, combatPixel);
        for (var enemy : encounterEnemies) enemy.drawCue(batch, combatPixel);
    }

    private boolean mapExitAvailable(String id) {
        if (!travel.propAvailable(id)) return false;
        if (MorningRoutine.DOOR.equals(travel.room().dialogueNode(id))) {
            return MorningRoutine.DOOR.equals(MorningRoutine.entry(MorningRoutine.DOOR, runProgress));
        }
        return true;
    }

    private void updateInteraction(double x, double y) {
        selectedTarget = null;
        if (input.focus() != Focus.GAMEPLAY || !input.active() || rowan.fallenOrFalling()) return;

        var aim = input.aim().orElse(null);
        int walkX = input.walkX();
        int walkY = input.walkY();
        if (aim != null && !aim.equals(lastAim)) mouseFacing = true;
        else if (walkX != 0 || walkY != 0) mouseFacing = false;
        lastAim = aim;
        var point = aim == null || !mouseFacing ? null : steadyWorldView.unproject(aim.screenX(), aim.screenY()).orElse(null);
        if (point != null && (point.x() != x || point.y() != y)) {
            facingX = point.x() - x;
            facingY = point.y() - y;
        } else if (walkX != 0 || walkY != 0) {
            facingX = walkX;
            facingY = walkY;
        }
        travel.updatePosition(x, y);
        var candidates = new ArrayList<>(travel.room().interactables().stream()
            .filter(target -> !travel.locked(target.id()))
            .filter(target -> travel.propAvailable(target.id()) || travel.room().doors().containsKey(target.id()))
            .filter(target -> !(WitnessSeals.CAMPAIGN.earned(runProgress, travel.room().witnessRecovery(target.id()))))
            .filter(target -> (travel.room().factSource(target.id()) == null && travel.room().dialogueNode(target.id()) == null
                && travel.room().witnessRecovery(target.id()) == null)
                || SolidOcclusion.clear(x, y, target.centerX(), target.centerY(), meleeWalls))
            .toList());
        for (var drop : runProgress.inventory().groundIn(travel.currentRoom())) {
            var pointOfLoot = drop.placement();
            if (Math.hypot(pointOfLoot.x() - x, pointOfLoot.y() - y) <= InteractionTargeting.REACH
                && SolidOcclusion.clear(x, y, pointOfLoot.x(), pointOfLoot.y(), meleeWalls)) {
                candidates.add(WorldLoot.target(drop));
            }
        }
        selectedTarget = InteractionTargeting.select(candidates, x, y, facingX, facingY).orElse(null);
        if (selectedTarget != null && mapExitAvailable(selectedTarget.id())) {
            minimap.observeExit(selectedTarget.id());
        }
        if (input.takePress(Action.INTERACT)) {
            if (selectedTarget == null) {
                failedAction();
                return;
            }
            if (WorldLoot.isLoot(selectedTarget)) {
                var result = runProgress.inventory().pickup(travel.currentRoom(), WorldLoot.id(selectedTarget));
                if (result == Inventory.Pickup.STORED) {
                    hud.showNotice("Item picked up: " + input.bindings().label(Control.INVENTORY) + " opens inventory", true);
                    audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
                    selectedTarget = null;
                } else if (result == Inventory.Pickup.FULL) {
                    hud.showNotice("Bag full. Item left on the ground.", false);
                    failedAction();
                }
                return;
            }
            if (!travel.propAvailable(selectedTarget.id())) {
                hud.showNotice(travel.room().barredPrompt(selectedTarget.id()), false);
                failedAction();
                return;
            }
            if (RoomTravel.COURTYARD.equals(travel.currentRoom()) && StarterRack.PROP_ID.equals(selectedTarget.id())) {
                stopFootsteps("practice rack");
                rowan.interruptTransient();
                slottedCombat.interrupt();
                starterRack = new StarterRackMenu();
                input.focus(Focus.MENU);
                audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
                return;
            }
            if (travel.room().shrines().contains(selectedTarget)) {
                requestedShrine = new SaveSnapshot.Shrine(travel.currentRoom(),
                    new ContentId("rogueknight:shrine/" + selectedTarget.id()));
                return;
            }
            var source = travel.room().factSource(selectedTarget.id());
            if (source != null) {
                inspectEvidence(source);
                // The brazier is also a separate campaign choice. Pure clues never change focus or combat state.
                if (travel.currentRoom().equals(RoomTravel.ENTRY) && selectedTarget.id().equals("brazier")) inspectBrazier();
                return;
            }
            var recovery = travel.room().witnessRecovery(selectedTarget.id());
            if (recovery != null) {
                if (WitnessSeals.CAMPAIGN.recover(runProgress, recovery, travel.currentRoom())) {
                    witnessEarned(WitnessSeals.CAMPAIGN.rule(recovery).orElseThrow().name());
                }
                return;
            }
            var node = travel.room().dialogueNode(selectedTarget.id());
            if (node != null) {
                openDialogue(node);
                return;
            }
            pendingArrival = travel.enter(selectedTarget.id()).orElse(null);
            if (pendingArrival == null) {
                String practiceAction = training == null ? null : training.interact(selectedTarget.id());
                lastAction = practiceAction == null ? selectedTarget.prompt() : practiceAction;
            }
        }
    }

    private void refreshJournal() {
        journalEntries = FieldJournal.entries(assets.content(), runProgress, id -> {
            var room = assets.rooms().get(id);
            return room != null ? room.title() : id.value();
        });
    }

    private void observeVisibleEnemies() {
        for (var enemy : encounterEnemies) {
            if (defeats.defeated(enemy.id())) continue;
            var point = enemy.position();
            if (FieldJournal.canObserve(playerPoint(), point, steadyWorldView.left(), steadyWorldView.bottom(),
                WorldViewport.WIDTH, WorldViewport.HEIGHT, meleeWalls)) {
                runProgress.observeEnemy(encounterTypes.get(enemy.id()), travel.currentRoom());
            }
        }
    }

    private void inspectEvidence(ContentId source) {
        var result = FactReveal.inspect(assets.content(), runProgress, source, travel.currentRoom());
        lastAction = result.knownHere().get(0).observation();
        if (!result.discovered().isEmpty()) {
            pendingDiscovery = result.discovered().get(0).name();
            hud.showNotice("Discovered: " + pendingDiscovery, true);
        } else hud.showNotice("Already recorded: " + result.knownHere().get(0).name(), true);
        Gdx.app.log("Knowledge", result.source().id() + " revealed " + result.discovered().size() + " new fact(s)");
    }

    private void inspectBrazier() {
        if (runProgress.flag(BrazierChoice.DECISION)) {
            var choice = runProgress.flag(BrazierChoice.BANK.flag) ? BrazierChoice.BANK : BrazierChoice.TEND;
            hud.showNotice("Brazier: " + choice.label, true);
            return;
        }
        openPanel(new DialoguePanelState.Page(DialoguePanel.ROWAN, "Sir Rowan",
            "Leave a light for others, or bank it until dawn?",
            List.of("Keep the flame lit", "Bank the embers")));
    }

    private void openDialogue(ContentId node) {
        dialogue = new DialogueConversation(assets.content(), MorningRoutine.entry(node, runProgress), runProgress);
        openPanel(dialogue.page());
    }

    private void openPanel(DialoguePanelState.Page page) {
        dialoguePanel = new DialoguePanelState(page);
        input.focus(Focus.DIALOGUE);
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    public Focus playFocus() {
        if (mapCutscene != null) return Focus.CINEMATIC;
        if (dialoguePanel != null) return Focus.DIALOGUE;
        if (inventoryPanel != null) return Focus.INVENTORY;
        return starterRack != null ? Focus.MENU : Focus.GAMEPLAY;
    }

    /** Also consumes a pending confirmation before an orderly close flushes autosaves. */
    public void updateDialogue() {
        try {
            updateDialoguePanel();
        } catch (RuntimeException error) {
            if (sceneLease == null) throw error;
            failMapScene(error);
        }
    }

    private void updateDialoguePanel() {
        if (dialoguePanel == null || input.focus() != Focus.DIALOGUE || !input.active()) return;
        if (input.takeMenuBack()) {
            closeDialogue(false);
            return;
        }
        int width = Gdx.graphics.getWidth(), height = Gdx.graphics.getHeight(), speed = access.charsPerSecond();
        if (dialoguePanel.revealed(speed)) {
            int rows = DialoguePanel.rows(width, height);
            boolean up = input.takePress(Action.WALK_UP) | input.takePress(Action.WALK_LEFT);
            boolean down = input.takePress(Action.WALK_DOWN) | input.takePress(Action.WALK_RIGHT);
            dialoguePanel.move((down ? 1 : 0) - (up ? 1 : 0), rows);
            dialoguePanel.scroll(input.takeDialogueScroll(), rows);
        }
        var pointer = input.takeMenuClick().orElse(null);
        int hit = pointer == null ? DialoguePanel.OUTSIDE
            : DialoguePanel.hit(dialoguePanel, width, height, pointer.screenX(), pointer.screenY(), speed);
        if (hit == DialoguePanel.CLOSE) {
            closeDialogue(false);
            return;
        }
        boolean confirm = input.takePress(Action.CONFIRM);
        if (!confirm && hit == DialoguePanel.OUTSIDE) return;
        int selected = dialoguePanel.confirm(hit >= 0 ? hit : -1, speed);
        input.suppressUntilRelease();
        if (selected == DialoguePanelState.REVEAL_ONLY) return;
        if (dialogue == null) {
            var choice = BrazierChoice.values()[selected];
            runProgress.commitChoice(BrazierChoice.DECISION, choice.flag);
            WitnessSeals.CAMPAIGN.awardForCommitments(runProgress).forEach(rule -> witnessEarned(rule.name()));
            Gdx.app.log("Choice", "Committed: " + choice.flag);
            closeDialogue(true);
        } else {
            boolean continuing = dialogue.confirm(selected);
            WitnessSeals.CAMPAIGN.awardForCommitments(runProgress).forEach(rule -> witnessEarned(rule.name()));
            if (!continuing) closeDialogue(true);
            else {
                dialoguePanel.open(dialogue.page());
                audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            }
        }
    }

    private void closeDialogue(boolean confirmed) {
        if (sceneLease != null) finishMapScene(confirmed ? Exit.COMPLETE : Exit.CANCEL);
        dialoguePanel = null;
        dialogue = null;
        input.focus(Focus.GAMEPLAY);
        audioProbe.interfaceCue(confirmed ? InterfaceCue.SELECT : InterfaceCue.CANCEL, halfSpeed);
    }

    private boolean pollMapScene() {
        var next = scenes.poll(play.x(), play.y(), runProgress).orElse(null);
        if (next == null) return false;
        sceneLease = next;
        Gdx.app.log("SceneTrigger", "Opened " + next.trigger().name());
        try {
            stopFootsteps("map scene");
            slottedCombat.interrupt();
            rowan.interruptTransient();
            shake.clear();
            if (next.trigger().scene() instanceof MapSceneTriggers.Dialogue speech) {
                openDialogue(speech.node());
            } else if (next.trigger().scene() instanceof MapSceneTriggers.Cutscene movie) {
                var path = movie.resource();
                try (var reader = Gdx.files.internal(path).reader("UTF-8")) {
                    var timeline = CutsceneLoader.read(reader, path);
                    mapCutsceneFinished = false;
                    input.focus(Focus.CINEMATIC);
                    mapCutscene = new CutsceneScreen(timeline, end -> end.commitTo(runProgress),
                        () -> mapCutsceneFinished = true, ignored -> {}, audioProbe::cinematicGain, access.textScale());
                    mapCutscene.show();
                } catch (java.io.IOException error) {
                    throw new java.io.UncheckedIOException(error);
                }
            }
        } catch (RuntimeException error) {
            failMapScene(error);
        }
        return true;
    }

    /** The cinematic owns an independent framebuffer, controls and camera. World ticks are frozen. */
    private boolean renderMapCutscene(float delta) {
        try {
            if (!input.active()) {
                if (!sceneInputPaused) mapCutscene.pause();
                sceneInputPaused = true;
            } else if (sceneInputPaused) {
                mapCutscene.resume();
                sceneInputPaused = false;
            }
            mapCutscene.render(delta);
            if (!mapCutsceneFinished) return true;
            finishMapScene(Exit.COMPLETE); // Natural finish and Space/Esc skip share the same end state.
        } catch (RuntimeException error) {
            failMapScene(error);
        }
        return false;
    }

    private void failMapScene(RuntimeException error) {
        String name = sceneLease == null ? "" : " '" + sceneLease.trigger().name() + "'";
        try {
            finishMapScene(Exit.ERROR);
        } catch (RuntimeException cleanup) {
            error.addSuppressed(cleanup);
        }
        Gdx.app.error("SceneTrigger", "Could not play map scene" + name, error);
    }

    private void cancelMapScene() {
        try {
            finishMapScene(Exit.CANCEL);
        } catch (RuntimeException cleanup) {
            Gdx.app.error("SceneTrigger", "Could not dispose canceled map scene", cleanup);
        }
    }

    private void finishMapScene(Exit exit) {
        var previous = sceneLease;
        sceneLease = null;
        boolean released = scenes.exit(previous, exit, runProgress, () -> {
            var cinematic = mapCutscene;
            mapCutscene = null;
            mapCutsceneFinished = false;
            sceneInputPaused = false;
            dialoguePanel = null;
            dialogue = null;
            try {
                if (cinematic != null) {
                    try { cinematic.hide(); }
                    finally { cinematic.dispose(); }
                }
            } finally {
                shake.clear();
                input.focus(Focus.GAMEPLAY);
                input.suppressUntilRelease();
                lastFrameNanos = System.nanoTime();
                worldView.follow(play.x(), play.y());
                steadyWorldView.follow(play.x(), play.y());
            }
        });
        if (released) Gdx.app.log("SceneTrigger", "Returned to gameplay after " + previous.trigger().name());
    }

    private Texture makePixel(int rgba) {
        var pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        try {
            pixel.setColor(rgba);
            pixel.fill();
            return new Texture(pixel);
        } finally {
            pixel.dispose();
        }
    }

    private void drawHighlight(RoomMap.Box b) {
        float x = b.x() - 2;
        float y = b.y() - 2;
        float w = b.width() + 4;
        float h = b.height() + 4;
        batch.begin();
        batch.draw(highlightPixel, x, y, w, 1);
        batch.draw(highlightPixel, x, y + h - 1, w, 1);
        batch.draw(highlightPixel, x, y + 1, 1, h - 2);
        batch.draw(highlightPixel, x + w - 1, y + 1, 1, h - 2);
        batch.end();
    }

    private void verifyInteractionTurn(RoomMap room) {
        var p = room.player();
        var door = InteractionTargeting.select(room.interactables(), p.x(), p.y(), 0, -1).orElseThrow();
        var brazier = InteractionTargeting.select(room.interactables(), p.x(), p.y(), -1, 0).orElseThrow();
        if (!"door".equals(door.id()) || !"brazier".equals(brazier.id()) || door.prompt().equals(brazier.prompt())) {
            throw new IllegalStateException("Ashwick interaction prompt did not change after turning");
        }
        Gdx.app.log("Room", "Verified one interaction prompt at a time: " + door.prompt() + " -> " + brazier.prompt());
    }

    private void loadRoom(RoomMap.Spawn spawn) {
        if (starterRack != null || inventoryPanel != null) {
            inventoryPanel = null;
            starterRack = null;
            if (!pauseMenu.open()) input.focus(Focus.GAMEPLAY);
        }
        cancelMapScene();
        if (RoomTravel.COURTYARD.equals(travel.currentRoom())) {
            runProgress.visitStoryRoom(travel.currentRoom());
            if (!runProgress.flag(WorldLoot.COURTYARD_STOCK)
                && runProgress.inventory().place(WorldLoot.practiceItem(runSeed))) {
                runProgress.setFlag(WorldLoot.COURTYARD_STOCK);
            }
        }
        var room = travel.room();
        exploration = new MapExploration(travel.currentRoom(), room, runProgress);
        minimap = new MinimapModel(travel.currentRoom(), room, runProgress);
        observeExploration(spawn.x(), spawn.y());
        scenes.enterRoom(MapSceneTriggers.read(room.source(), travel.currentRoom(), room.map()));
        if (mapRenderer != null) mapRenderer.dispose();
        mapRenderer = new OrthogonalTiledMapRenderer(room.map(), 1f, batch);
        depthRenderer = new RoomDepthRenderer(room.map());
        meleeWalls = room.collision().stream().map(box -> new Bounds(box.x(), box.y(), box.width(), box.height())).toList();
        scout = debug == null ? null : debug.perceptionScout(room);
        scoutSample = null;
        navPreview = null;
        hitFeedback.clear();
        worldDecorations.clear();
        slottedCombat.resetRoom();
        combatArtPreview.clear();
        shake.clear();
        captions.clear();
        wasWalking = false;
        audioProbe.clearSpatial();
        rowanPush.clear();
        enemyPreview = null;
        bossStrikeQueued = false;
        flaskQueued = false;
        requestedShrine = null;
        hudStatsQueued = false;
        bossCleared = runProgress.flag(ASHWICK_BOSS_CLEAR) && travel.currentRoom().equals(RoomTravel.ENTRY);
        encounterEnemies.clear();
        encounterFlags.clear();
        encounterTypes.clear();
        var roomId = travel.currentRoom();
        var roomIds = assets.rooms().keySet().stream().map(Object::toString).sorted().toList();
        long roomOffset = (long) roomIds.indexOf(roomId.toString()) << 32;
        var threat = assets.activeThreat();
        var placements = EncounterSpawns.plan(room, roomId, spawn, runSeed, assets.content(), runProgress.outcomes(), threat);
        for (var placement : placements) {
            long id = 1000L + roomOffset + placement.markerIndex();
            var flag = new ContentId("rogueknight:flag/defeated/" + roomId.value().replace(':', '/')
                + "/" + placement.marker().name());
            encounterFlags.put(id, flag);
            encounterTypes.put(id, placement.enemy().id());
            if (!defeats.defeated(id)) {
                encounterEnemies.add(new EnemyCombatant(room, placement.marker().feet(), id,
                    placement.enemy().name(), placement.enemy().maxHealth(), threat));
            }
        }
        encounterActive = !encounterEnemies.isEmpty();
        if (encounterActive) Gdx.app.log("Encounter", roomId + " seed " + runSeed + ": "
            + placements.stream().map(p -> p.marker().name() + "=" + p.enemy().id()
                + " (" + threat.scaleHealth(p.enemy().maxHealth()) + " HP)").toList());
        projectilePreview = debug == null ? null : new ProjectilePreview();
        pendingProjectile = null;
        floorZone = null;
        floorZoneQueued = false;
        training = room.spawns().containsKey("training-dummy")
            ? practiceRooms.computeIfAbsent(room, TrainingCourtyard::new) : null;
        sparringTargets = debug == null ? List.of() : roomTargets.computeIfAbsent(room, debug::sparringTargets)
            .stream().filter(target -> !defeats.despawned(target.id())).toList();
        if (play != null) completedRoomTicks += play.ticks();
        rowan.interrupt();
        testStrikeQueued = false;
        play = new PlaySimulation(FootCollision.forRoom(room), spawn.x(), spawn.y(), this::stepRowan,
            attributes, () -> {
                var push = rowanPush.step();
                return push == null ? rowan.actionMotion() : push;
            });
        worldView.follow(spawn.x(), spawn.y());
        steadyWorldView.follow(spawn.x(), spawn.y());
        selectedTarget = null;
        lastAction = "";
        lastFrameNanos = System.nanoTime();
        input.clearPresses();
    }

    private void verifyRoomTravel() {
        var route = new RoomTravel(assets.rooms(), RoomTravel.ENTRY);
        var outside = route.enter("door").orElseThrow();
        if (!outside.room().equals(RoomTravel.COURTYARD)
            || !outside.spawn().equals(route.room().spawns().get("from-entry"))
            || route.enter("courtyard-return").isPresent()) {
            throw new IllegalStateException("Courtyard arrival or re-entry lock did not work");
        }
        route.updatePosition(outside.spawn().x(), outside.spawn().y() - 26);
        var inside = route.enter("courtyard-return").orElseThrow();
        if (!inside.room().equals(RoomTravel.ENTRY)
            || !inside.spawn().equals(route.room().spawns().get("from-courtyard"))
            || route.enter("door").isPresent()) {
            throw new IllegalStateException("Named Ashwick return point or re-entry lock did not work");
        }
        Gdx.app.log("Room", "Verified courtyard round trip, named arrival spawns, and no immediate re-entry either way.");
    }

    private void verifyCollisions(RoomMap room) {
        var collision = FootCollision.forRoom(room);
        // West face of the northwest pillar in the authored Ashwick room.
        var pillar = new PlaySimulation(collision, 104, 216);
        pillar.step(1, 1);
        if (pillar.x() != 104 || pillar.y() <= 216) {
            throw new IllegalStateException("Player did not slide along the Ashwick pillar");
        }
        for (int i = 0; i < 24; i++) pillar.step(1, 1);
        if (pillar.x() <= 104) throw new IllegalStateException("Player did not clear the pillar corner");

        var outside = room.spawns().get("entry-outside");
        var edge = new PlaySimulation(collision, outside.x(), outside.y());
        for (int i = 0; i < 60; i++) edge.step(0, -1);
        if (edge.y() != FootCollision.HEIGHT / 2.0) {
            throw new IllegalStateException("Player crossed the Ashwick map edge");
        }
        Gdx.app.log("Room", "Verified foot-box sliding at the Ashwick pillar and blocking at the map edge.");
    }

    private void verifyDoorway(RoomMap room) {
        var inside = room.player();
        var outside = room.spawns().get("entry-outside");
        if (outside == null || !room.hasClearPassage(inside, outside, RoomMap.PLAYER_SIZE)) {
            throw new IllegalStateException("Ashwick doorway does not fit Rowan's footprint");
        }
        var besideLeaf = new RoomMap.Spawn(outside.x() + 24, outside.y());
        var insideBesideLeaf = new RoomMap.Spawn(inside.x() + 24, inside.y());
        if (room.hasClearPassage(insideBesideLeaf, besideLeaf, RoomMap.PLAYER_SIZE)) {
            throw new IllegalStateException("Doorway check should detect the open leaf's collision footprint");
        }
        Gdx.app.log("Room", "Verified 16px player passage through the Tiled doorway; the open door leaf blocks the offset route.");
    }

    public String resumeShrineLabel() {
        var shrine = runProgress.shrine();
        var arrival = travel.resolveShrine(shrine);
        if (RoomTravel.COTTAGE.equals(arrival.room())) return "the bedside";
        return "the shrine in " + assets.rooms().get(arrival.room()).title();
    }

    public SaveSnapshot saveAtResumeShrine() {
        var checkpoint = runProgress.shrine();
        var arrival = travel.resolveShrine(checkpoint);
        if (!arrival.room().equals(checkpoint.roomId()) || assets.rooms().get(arrival.room()).shrineSpawn(checkpoint.shrineId()) == null) {
            checkpoint = new SaveSnapshot.Shrine(RoomTravel.ENTRY, SaveSlots.OPENING_SHRINE);
        }
        var point = arrival.spawn();
        var actor = new SaveSnapshot.Player(arrival.room(), point.x(), point.y(), ActorFacing.SOUTH, attributes.base(),
            resources.health().capacity(), resources.focus().capacity(), resources.stamina().capacity(), flask.capacity());
        return runProgress.snapshotAtShrine(actor, completedRoomTicks + play.ticks(), checkpoint);
    }

    public void reloadDisplayOptions() {
        showDamageNumbers = Gdx.app.getPreferences("rogueknight-ui").getBoolean("damage-numbers", true);
    }

    public void cycleLoadout(int slot, int direction) { runProgress.cycleLoadout(slot, direction); }

    public AutosaveQueue autosave() { return runProgress.autosave(); }

    public SaveSnapshot autosaveSnapshot(SaveSnapshot anchor) {
        long ticks = completedRoomTicks + play.ticks();
        var player = gearStats.capCheckpoint(anchor.player());
        if (CottageInspections.departureConfirmed(player.roomId(), runProgress)) {
            var checkpoint = CottageInspections.ASHWICK_CHECKPOINT;
            var arrival = travel.resolveShrine(checkpoint);
            return runProgress.snapshotAtShrine(CottageInspections.entryPlayer(player, arrival.spawn()), ticks, checkpoint);
        }
        return runProgress.snapshot(player, ticks);
    }

    public SaveSnapshot.Shrine takeShrineRequest() {
        var checkpoint = requestedShrine;
        requestedShrine = null;
        return checkpoint;
    }

    public SaveSnapshot snapshot(SaveSnapshot.Shrine checkpoint) {
        if (play == null || resources.health().current() == 0) return null;
        boolean rest = checkpoint != null;
        var actor = new SaveSnapshot.Player(travel.currentRoom(), play.x(), play.y(), rowan.pose().facing(),
            attributes.base(), rest ? resources.health().capacity() : resources.health().current(),
            resources.focus().current(), resources.stamina().current(), rest ? flask.capacity() : flask.charges());
        long ticks = completedRoomTicks + play.ticks();
        return rest ? runProgress.snapshotAtShrine(actor, ticks, checkpoint) : runProgress.snapshot(actor, ticks);
    }

    /** Apply rest only after the caller has successfully written the staged snapshot. */
    public void applyShrineRest(SaveSnapshot.Shrine checkpoint) {
        runProgress.activateShrine(checkpoint);
        resources.health().recover(resources.health().capacity());
        flask.restoreCharges(flask.capacity());
    }

    public void saveMessage(String text, boolean success) { hud.showNotice(text, success); }

    private void witnessEarned(String region) {
        pendingWitness = "Witness seal: " + region;
        hud.showNotice(pendingWitness, true);
    }

    public void autosaveComplete() {
        String notice = pendingWitness != null ? pendingWitness + " (saved)"
            : pendingDiscovery == null ? "Progress autosaved" : "Discovered: " + pendingDiscovery + " (saved)";
        saveMessage(notice, true);
        pendingDiscovery = null;
        pendingWitness = null;
    }

    public void manualSaveComplete() {
        gearStats.checkpointWritten();
        pendingDiscovery = null;
        pendingWitness = null;
    }

    @Override
    public void dispose() {
        slottedCombat.interrupt();
        cancelMapScene();
        try {
            if (hud != null) {
                audioProbe.clearSpatial();
                hud.dispose();
            }
            if (debug != null) debug.dispose();
            if (mapRenderer != null) mapRenderer.dispose();
            if (highlightPixel != null) highlightPixel.dispose();
            if (combatPixel != null) combatPixel.dispose();
            if (impactFont != null) impactFont.dispose();
            if (font != null) font.dispose();
        } finally {
            font = null;
            try {
                if (worldEffects != null) worldEffects.dispose();
            } finally {
                worldEffects = null;
                disposeFramebufferAndBatch();
            }
        }
        if (logLifecycle) Gdx.app.log("Rogueknight", "Disposed " + route + " screen resources.");
    }

    private void disposeFramebufferAndBatch() {
        try {
            if (worldFramebuffer != null) worldFramebuffer.dispose();
        } finally {
            worldFramebuffer = null;
            if (batch != null) batch.dispose();
            batch = null;
        }
    }
}

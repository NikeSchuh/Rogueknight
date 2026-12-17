package io.github.nikeschuh.rogueknight;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import io.github.nikeschuh.rogueknight.input.ActionInput;
import io.github.nikeschuh.rogueknight.input.ActionInput.Focus;
import io.github.nikeschuh.rogueknight.input.ActionInput.Action;
import io.github.nikeschuh.rogueknight.assets.GameAssets;
import io.github.nikeschuh.rogueknight.audio.AudioBuses;
import io.github.nikeschuh.rogueknight.audio.AudioProbe;
import io.github.nikeschuh.rogueknight.audio.InterfaceCue;
import io.github.nikeschuh.rogueknight.audio.VolumeOptions;
import io.github.nikeschuh.rogueknight.audio.VolumeOptions.Channel;
import io.github.nikeschuh.rogueknight.ui.VolumeOptionsView;
import io.github.nikeschuh.rogueknight.ui.DisplayOptionsView;
import io.github.nikeschuh.rogueknight.ui.ControlsView;
import io.github.nikeschuh.rogueknight.ui.AccessibilityView;
import io.github.nikeschuh.rogueknight.access.AccessOptions;
import io.github.nikeschuh.rogueknight.input.KeyBindings;
import io.github.nikeschuh.rogueknight.display.DisplayOptions;
import io.github.nikeschuh.rogueknight.display.GdxDisplay;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.cinematic.Prologue;
import io.github.nikeschuh.rogueknight.screen.ScaffoldScreen;
import io.github.nikeschuh.rogueknight.screen.PlayDebugView;
import io.github.nikeschuh.rogueknight.save.SaveNotice;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveStore;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import io.github.nikeschuh.rogueknight.ui.TitleMenu;
import io.github.nikeschuh.rogueknight.ui.PauseMenu;
import io.github.nikeschuh.rogueknight.ui.PauseMenuView;
import io.github.nikeschuh.rogueknight.ui.AbilityLoadoutView;
import io.github.nikeschuh.rogueknight.ui.TitleMenu.Page;
import io.github.nikeschuh.rogueknight.ui.TitleMenuView;
import io.github.nikeschuh.rogueknight.ui.SaveSlotMenu;
import io.github.nikeschuh.rogueknight.ui.SlotConfirmationView;
import io.github.nikeschuh.rogueknight.ui.TitleMenu.SlotAction;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import java.time.Clock;
import java.io.IOException;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;
import java.util.List;
import java.nio.file.Path;

import java.util.function.LongSupplier;
import java.util.function.Supplier;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter;
import io.github.nikeschuh.rogueknight.screen.ScreenRouter.Route;

public final class RogueknightGame extends ApplicationAdapter {
    private final boolean smokeTest;
    private final ScreenRouter screens;
    private final boolean simulateMissing;
    private final boolean halfSpeed;
    private final LongSupplier seeds;
    private final SaveSlots slots;
    private final String accessibilityProfile;
    private List<SaveSlots.Summary> slotRows = List.of();
    private SaveNotice saveNotice = SaveNotice.EMPTY;
    private SaveSnapshot activeSave;
    private Prologue prologue;
    private ScaffoldScreen playScreen;
    private final TitleMenu titleMenu = new TitleMenu();
    private SaveStore.Revision confirmedRevision;
    private int activeSlot;
    private long nextAutosaveAttempt;
    private final ActionInput input = new ActionInput();
    private GameAssets assets;
    private final AudioBuses audio = new AudioBuses();
    private AudioProbe audioProbe;
    private VolumeOptions volumeOptions;
    private Channel draggedVolume;
    private DisplayOptions displayOptions;
    private int displaySelection;
    private AccessOptions access;
    private int accessSelection;
    private long accessPreviewStart;
    private int controlSelection;
    private String controlNotice = "";
    private long lastVolumePreview;
    private final PauseMenu pauseMenu = new PauseMenu();
    private String pauseError = "";
    private boolean bootReady;
    private int smokePasses;

    public RogueknightGame(boolean smokeTest, boolean simulateMissing, boolean halfSpeed,
                           LongSupplier seeds, Supplier<PlayDebugView> debugFactory, Path savePath, String accessibilityProfile) {
        this.smokeTest = smokeTest;
        this.simulateMissing = simulateMissing;
        this.halfSpeed = halfSpeed;
        this.slots = new SaveSlots(savePath, Clock.systemUTC());
        this.seeds = seeds;
        this.accessibilityProfile = accessibilityProfile;
        screens = new ScreenRouter(route -> {
            boolean playRoute = route == Route.PLAY;
            long seed = playRoute ? activeSave != null ? activeSave.seed() : seeds.getAsLong() : 0L;
            var screen = new ScaffoldScreen(route, smokeTest, assets, input, pauseMenu, volumeOptions, displayOptions, () -> displaySelection, () -> controlSelection, () -> controlNotice, access, () -> accessSelection,
                () -> (System.nanoTime() - accessPreviewStart) / 1e9, () -> pauseError, seed,
                playRoute ? debugFactory.get() : null, audioProbe, halfSpeed,
                () -> slotRows, titleMenu, () -> !audio.mix(AudioBuses.Bus.INTERFACE).muted(), () -> saveNotice, activeSave);
            playScreen = playRoute ? screen : null;
            return screen;
        });
    }

    @Override
    public void create() {
        input.focus(Focus.MENU);
        Gdx.input.setInputProcessor(input);
        var content = ContentLoader.loadBundled();
        Gdx.app.log("Content", "Loaded " + content.enemies().size() + " enemies and "
            + content.encounters().size() + " encounters.");
        assets = new GameAssets(simulateMissing, content);
        audioProbe = new AudioProbe(audio);
        var prefs = Gdx.app.getPreferences("rogueknight-ui");
        volumeOptions = new VolumeOptions(audio, prefs);
        input.bindings().load(prefs);
        access = new AccessOptions(Gdx.app.getPreferences(accessibilityProfile));
        var graphicsMode = new GdxDisplay(Gdx.graphics);
        if (!smokeTest) graphicsMode.load(prefs);
        displayOptions = new DisplayOptions(graphicsMode, System::nanoTime, mode -> GdxDisplay.save(prefs, mode));
        audio.setMuted(AudioBuses.Bus.INTERFACE, Gdx.app.getPreferences("rogueknight-ui").getBoolean("mute-interface", false));
        screens.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        screens.goTo(Route.BOOT);
    }

    @Override
    public void resize(int width, int height) {
        screens.resize(width, height);
    }

    @Override
    public void render() {
        if (prologue != null) {
            prologue.render(Gdx.graphics.getDeltaTime());
            if (prologue.finished()) {
                closePrologue();
                enterPlay();
            }
            input.clearPresses();
            return;
        }
        if (displayOptions.tick()) {
            displaySelection = 0;
            input.suppressUntilRelease();
        }
        // Pause owns this entire frame, even when the OS delivers a click in the same event batch.
        boolean openedPause = !smokeTest && screens.route() == Route.PLAY && !pauseMenu.open()
            && input.focus() == Focus.GAMEPLAY && input.takePress(Action.PAUSE);
        if (openedPause) pausePlay(true);
        if (!smokeTest && screens.route() == Route.PLAY && !openedPause
            && (input.focus() == Focus.GAMEPLAY || (input.focus() == Focus.MENU && pauseMenu.page() == PauseMenu.Page.MAIN))
            && input.takePress(Action.WORLD_MAP)) playScreen.openWorldMap();
        boolean mapOwnedFrame = screens.route() == Route.PLAY && playScreen.worldMapOpen();
        screens.render(Gdx.graphics.getDeltaTime());
        if (screens.route() == Route.BOOT) {
            // Draw the completed progress/report before changing screens.
            if (bootReady) {
                if (!smokeTest) {
                    refreshTitleSlots();
                    titleMenu.home(slotRows);
                }
                screens.goTo(Route.TITLE);
            } else bootReady = assets.update();
            input.clearPresses();
            return;
        }
        if (smokeTest) {
            advanceSmokeTest();
            return;
        }

        switch (screens.route()) {
            case BOOT -> throw new IllegalStateException("Boot is handled by the loader");
            case TITLE -> updateTitle();
            case PLAY -> {
                var shrine = playScreen.takeShrineRequest();
                if (shrine != null) saveActiveSlot(shrine);
                else if (!mapOwnedFrame) {
                    if (pauseMenu.open() && !openedPause) updatePauseMenu();
                    else if (input.takePress(Action.SAVE)) saveActiveSlot(null);
                }
                flushAutosave(false);
            }
        }
        input.clearPresses();
    }

    private void pausePlay(boolean sound) {
        if (pauseMenu.open()) return;
        pauseMenu.enter(PauseMenu.Page.MAIN);
        pauseError = "";
        input.focus(Focus.MENU);
        if (sound) audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private void updatePauseMenu() {
        if (pauseMenu.page() == PauseMenu.Page.LOADOUT) {
            updateLoadout();
            return;
        }
        if (pauseMenu.page() == PauseMenu.Page.ACCESSIBILITY) {
            updateAccessibility(pauseMenu::back);
            return;
        }
        if (pauseMenu.page() == PauseMenu.Page.CONTROLS) {
            updateControls(pauseMenu::back);
            return;
        }
        if (pauseMenu.page() == PauseMenu.Page.DISPLAY) {
            updateDisplayOptions(pauseMenu::back);
            return;
        }
        if (pauseMenu.page() == PauseMenu.Page.AUDIO) {
            updateVolumeOptions(pauseMenu::back);
            return;
        }
        if (input.takeMenuBack()) {
            pauseMenu.back();
            pauseError = "";
            input.suppressUntilRelease();
            if (!pauseMenu.open()) input.focus(playScreen.playFocus());
            audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
            return;
        }
        if (pauseMenu.page() == PauseMenu.Page.MAIN && input.takePress(Action.SAVE)) {
            saveActiveSlot(null);
            return;
        }
        if (input.takePress(Action.WALK_UP)) pauseMenu.move(-1);
        if (input.takePress(Action.WALK_DOWN)) pauseMenu.move(1);
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int choice = PauseMenuView.rowAt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(),
                aim.screenX(), aim.screenY(), pauseMenu);
            if (choice < 0) return;
            pauseMenu.select(choice);
        } else if (!input.takePress(Action.CONFIRM)) return;
        input.suppressUntilRelease();
        pauseError = "";

        switch (pauseMenu.page()) {
            case MAIN -> {
                if (pauseMenu.selected() == 5) {
                    playScreen.openWorldMap();
                    return;
                }
                var page = switch (pauseMenu.selected()) {
                    case 0 -> PauseMenu.Page.CLOSED;
                    case 1 -> PauseMenu.Page.OPTIONS;
                    case 2 -> PauseMenu.Page.RETURN_TO_SHRINE;
                    case 3 -> PauseMenu.Page.SAVE_AND_QUIT;
                    default -> PauseMenu.Page.LOADOUT;
                };
                pauseMenu.enter(page);
                if (!pauseMenu.open()) input.focus(playScreen.playFocus());
                audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            }
            case OPTIONS -> {
                activateOption(pauseMenu.selected(), () -> pauseMenu.enter(PauseMenu.Page.AUDIO),
                    () -> pauseMenu.enter(PauseMenu.Page.DISPLAY), () -> pauseMenu.enter(PauseMenu.Page.CONTROLS),
                    () -> pauseMenu.enter(PauseMenu.Page.ACCESSIBILITY), pauseMenu::back);
                playScreen.reloadDisplayOptions();
            }
            case RETURN_TO_SHRINE -> {
                if (pauseMenu.selected() == 0) pauseMenu.back();
                else {
                    playScreen.returnToShrine();
                    pauseMenu.enter(PauseMenu.Page.CLOSED);
                    input.focus(playScreen.playFocus());
                }
                audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            }
            case SAVE_AND_QUIT -> {
                if (pauseMenu.selected() == 0) {
                    pauseMenu.back();
                    audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
                } else saveAndQuit();
            }
            case CLOSED, AUDIO, DISPLAY, CONTROLS, ACCESSIBILITY, LOADOUT -> {}
        }
    }

    private void updateLoadout() {
        if (input.takeMenuBack()) {
            closeLoadout();
            return;
        }
        if (input.takePress(Action.WALK_UP)) pauseMenu.move(-1);
        if (input.takePress(Action.WALK_DOWN)) pauseMenu.move(1);
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int target = AbilityLoadoutView.rowAt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), aim.screenX(), aim.screenY());
            if (target < 0) return;
            pauseMenu.select(target);
        }
        boolean confirm = input.takePress(Action.CONFIRM) || pointer.isPresent();
        int slot = pauseMenu.selected();
        if (slot == AbilityLoadoutView.BACK) {
            if (confirm) closeLoadout();
            return;
        }
        int direction = input.takePress(Action.WALK_LEFT) ? -1
            : input.takePress(Action.WALK_RIGHT) || confirm ? 1 : 0;
        if (direction == 0) return;
        playScreen.cycleLoadout(slot, direction);
        pauseError = "";
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private void closeLoadout() {
        pauseMenu.back();
        pauseError = "";
        input.suppressUntilRelease();
        audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
    }

    private void saveAndQuit() {
        try {
            saveSnapshot(playScreen.saveAtResumeShrine());
            Gdx.app.exit();
        } catch (IOException failure) {
            pauseError = "Save failed. The game is still open.";
            Gdx.app.error("Save", "Could not save before quitting", failure);
            audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
        }
    }

    private void refreshTitleSlots() { slotRows = slots.list(this::playable); }

    private boolean playable(SaveSnapshot.Player player) {
        var room = assets.rooms().get(player.roomId());
        return room != null && FootCollision.forRoom(room).canStand(player.x(), player.y());
    }

    private void updateTitle() {
        if (titleMenu.page() == Page.ACCESSIBILITY) {
            updateAccessibility(titleMenu::back);
            return;
        }
        if (titleMenu.page() == Page.CONTROLS) {
            updateControls(titleMenu::back);
            return;
        }
        if (titleMenu.page() == Page.DISPLAY) {
            updateDisplayOptions(titleMenu::back);
            return;
        }
        if (titleMenu.page() == Page.AUDIO) {
            updateVolumeOptions(titleMenu::back);
            return;
        }
        if (titleMenu.confirmation() != null) {
            updateSlotConfirmation();
            return;
        }
        if (input.takeMenuBack()) {
            if (titleMenu.page() == Page.MAIN || assets.room() == null) Gdx.app.exit();
            else {
                titleMenu.back();
                input.suppressUntilRelease();
                saveNotice = SaveNotice.EMPTY;
                audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
            }
            return;
        }
        if (assets.room() == null || slotRows.isEmpty()) return;
        int direction = input.takePress(Action.WALK_UP) ? -1 : input.takePress(Action.WALK_DOWN) ? 1 : 0;
        if (direction != 0) {
            titleMenu.move(direction);
            saveNotice = SaveNotice.EMPTY;
            audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
        }
        boolean picking = titleMenu.page() == Page.NEW_GAME || titleMenu.page() == Page.LOAD_GAME;
        if (picking && input.takePress(Action.DELETE_SLOT)) {
            requestSlotChange(SlotAction.DELETE, titleMenu.selected() + 1);
            return;
        }
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int width = Gdx.graphics.getWidth();
            boolean buttons = titleMenu.page() == Page.MAIN || titleMenu.page() == Page.OPTIONS;
            int row = buttons ? TitleMenuView.rowAt(width, aim.screenX(), aim.screenY(), titleMenu.rowCount())
                : SaveSlotMenu.rowAt(width, aim.screenX(), aim.screenY());
            if (row < 0) return;
            titleMenu.select(row);
            saveNotice = SaveNotice.EMPTY;
            if (picking && SaveSlotMenu.deleteHit(width, aim.screenX())) {
                requestSlotChange(SlotAction.DELETE, row + 1);
                return;
            }
        }
        if (pointer.isEmpty() && !input.takePress(Action.CONFIRM)) return;
        switch (titleMenu.page()) {
            case MAIN -> activateMain();
            case NEW_GAME -> {
                int slot = titleMenu.selected() + 1;
                if (slotRows.get(slot - 1).occupied()) requestSlotChange(SlotAction.OVERWRITE, slot);
                else openSlot(slot, true);
            }
            case LOAD_GAME -> openSlot(titleMenu.selected() + 1, false);
            case OPTIONS -> activateOption(titleMenu.selected(), () -> titleMenu.open(Page.AUDIO, 0),
                () -> titleMenu.open(Page.DISPLAY, 0), () -> titleMenu.open(Page.CONTROLS, 0),
                () -> titleMenu.open(Page.ACCESSIBILITY, 0), titleMenu::back);
            case AUDIO, DISPLAY, CONTROLS, ACCESSIBILITY -> {}
        }
    }

    private void activateMain() {
        refreshTitleSlots();
        switch (TitleMenu.Command.values()[titleMenu.selected()]) {
            case NEW_GAME -> openTitlePage(Page.NEW_GAME, slotRows.stream().filter(TitleMenu::canCreate)
                .findFirst().map(slot -> slot.number() - 1).orElse(0));
            case CONTINUE -> TitleMenu.continueSlot(slotRows).ifPresentOrElse(
                slot -> openSlot(slot, false), () -> audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed));
            case LOAD_GAME -> openTitlePage(Page.LOAD_GAME, TitleMenu.continueSlot(slotRows).orElse(1) - 1);
            case OPTIONS -> openTitlePage(Page.OPTIONS, 0);
            case QUIT -> Gdx.app.exit();
        }
    }

    private void requestSlotChange(SlotAction action, int slot) {
        refreshTitleSlots();
        if (!slotRows.get(slot - 1).occupied()) {
            audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
            return;
        }
        try {
            confirmedRevision = slots.revision(slot);
            if (!confirmedRevision.occupied()) throw new IOException("Slot is now empty");
            titleMenu.confirm(action, slot);
            input.suppressUntilRelease();
            audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
        } catch (IOException failure) {
            reportSlotChangeFailure(failure);
        }
    }

    private void updateSlotConfirmation() {
        if (input.takeMenuBack()) {
            cancelSlotChange();
            return;
        }
        if (input.takePress(Action.WALK_LEFT)) titleMenu.chooseConfirmation(false);
        if (input.takePress(Action.WALK_RIGHT)) titleMenu.chooseConfirmation(true);
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int button = SlotConfirmationView.buttonAt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), aim.screenX(), aim.screenY());
            if (button < 0) return;
            titleMenu.chooseConfirmation(button == 1);
        } else if (!input.takePress(Action.CONFIRM)) return;
        var change = titleMenu.confirmation();
        if (!change.destructiveSelected()) {
            cancelSlotChange();
            return;
        }

        var revision = confirmedRevision;
        confirmedRevision = null;
        titleMenu.cancelConfirmation();
        input.suppressUntilRelease();
        try {
            if (change.action() == SlotAction.OVERWRITE) {
                createSlot(change.slot(), revision);
            } else {
                slots.delete(change.slot(), revision);
                refreshTitleSlots();
                saveNotice = new SaveNotice("Slot " + change.slot() + " deleted", "", false);
                audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
            }
        } catch (IOException failure) {
            reportSlotChangeFailure(failure);
        }
    }

    private void cancelSlotChange() {
        titleMenu.cancelConfirmation();
        confirmedRevision = null;
        input.suppressUntilRelease();
        audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
    }

    private void reportSlotChangeFailure(IOException failure) {
        refreshTitleSlots();
        var reason = SaveNotice.failure(failure);
        saveNotice = failure instanceof SaveStore.SlotChanged
            ? new SaveNotice("Slot changed; review it again", "No change was applied by the game.", true)
            : failure.getCause() instanceof io.github.nikeschuh.rogueknight.save.SaveCodec.UnsupportedVersion ? reason
            : new SaveNotice("Could not change the slot", "Check the save directory before retrying.", true);
        audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
        Gdx.app.error("Save", "Confirmed slot operation failed", failure);
    }

    private void createSlot(int slot, SaveStore.Revision overwrite) throws IOException {
        // Prepare and validate the opening before replacing an existing save.
        final Prologue opening;
        try {
            opening = new Prologue(assets.rooms().get(RoomTravel.COTTAGE), seeds.getAsLong(),
                audioProbe::cinematicGain, access.textScale());
        } catch (RuntimeException failure) {
            throw new IOException("Could not prepare the opening scene", failure);
        }
        try {
            var snapshot = overwrite == null ? slots.createNew(slot, opening.bedside())
                : slots.overwrite(slot, opening.bedside(), overwrite);
            selectSlot(slot, snapshot);
        } catch (IOException | RuntimeException | Error failure) {
            try { opening.close(); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        prologue = opening;
        input.focus(Focus.CINEMATIC);
        if (!input.active()) prologue.pause();
    }

    private void selectSlot(int slot, SaveSnapshot snapshot) {
        activeSlot = slot;
        activeSave = snapshot;
        nextAutosaveAttempt = 0;
        input.suppressUntilRelease();
        pauseMenu.enter(PauseMenu.Page.CLOSED);
    }

    private void startSlot(int slot, SaveSnapshot snapshot) {
        selectSlot(slot, snapshot);
        enterPlay();
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private void enterPlay() {
        input.focus(Focus.GAMEPLAY);
        screens.goTo(Route.PLAY);
    }

    private void closePrologue() {
        var outgoing = prologue;
        prologue = null;
        if (outgoing != null) outgoing.close();
    }

    private void openTitlePage(Page page, int selected) {
        titleMenu.open(page, selected);
        saveNotice = SaveNotice.EMPTY;
        input.suppressUntilRelease();
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private void activateOption(int selected, Runnable audioPage, Runnable displayPage, Runnable controlsPage, Runnable accessibilityPage, Runnable back) {
        var prefs = Gdx.app.getPreferences("rogueknight-ui");
        switch (selected) {
            case 0 -> prefs.putBoolean("damage-numbers", !prefs.getBoolean("damage-numbers", true)).flush();
            case 1 -> {
                boolean muted = !audio.mix(AudioBuses.Bus.INTERFACE).muted();
                audio.setMuted(AudioBuses.Bus.INTERFACE, muted);
                prefs.putBoolean("mute-interface", muted).flush();
            }
            case 2 -> {
                volumeOptions.begin();
                draggedVolume = null;
                lastVolumePreview = 0;
                audioPage.run();
                input.suppressUntilRelease();
            }
            case 3 -> {
                displayOptions.begin();
                displaySelection = 0;
                displayPage.run();
                input.suppressUntilRelease();
            }
            case 4 -> {
                controlSelection = 0;
                controlNotice = "";
                controlsPage.run();
                input.suppressUntilRelease();
            }
            case 5 -> {
                accessSelection = 0;
                accessPreviewStart = System.nanoTime();
                accessibilityPage.run();
                input.suppressUntilRelease();
            }
            default -> {
                back.run();
                input.suppressUntilRelease();
            }
        }
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private void updateAccessibility(Runnable back) {
        if (input.takeMenuBack()) {
            back.run();
            input.suppressUntilRelease();
            return;
        }
        int count = AccessibilityView.BACK + 1;
        if (input.takePress(Action.WALK_UP)) accessSelection = Math.floorMod(accessSelection - 1, count);
        if (input.takePress(Action.WALK_DOWN)) accessSelection = (accessSelection + 1) % count;
        if (input.takePress(Action.WALK_LEFT)) adjustAccessibility(-1);
        if (input.takePress(Action.WALK_RIGHT)) adjustAccessibility(1);
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int row = AccessibilityView.rowAt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), aim.screenX(), aim.screenY());
            if (row < 0) return;
            accessSelection = row;
        } else if (!input.takePress(Action.CONFIRM)) return;
        if (accessSelection == AccessibilityView.BACK) {
            back.run();
            input.suppressUntilRelease();
        } else adjustAccessibility(1);
    }

    private void adjustAccessibility(int direction) {
        if (accessSelection == AccessibilityView.BACK) return;
        access.adjust(AccessOptions.Option.values()[accessSelection], direction);
        accessPreviewStart = System.nanoTime();
        audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
    }

    private void updateControls(Runnable back) {
        if (input.capturingKey()) {
            input.takeCapturedKey().ifPresent(key -> {
                if (key == com.badlogic.gdx.Input.Keys.ESCAPE) {
                    input.endKeyCapture();
                    controlNotice = "";
                    audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
                    return;
                }
                var control = KeyBindings.Control.values()[controlSelection];
                controlNotice = input.bindings().bind(control, key);
                if (controlNotice.isEmpty()) {
                    input.endKeyCapture();
                    saveControls();
                    controlNotice = control.label + " set to " + input.bindings().label(control) + ".";
                    audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
                } else audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
            });
            return;
        }
        if (input.takeMenuBack()) {
            back.run();
            input.suppressUntilRelease();
            return;
        }
        if (input.takePress(Action.WALK_UP)) controlSelection = Math.floorMod(controlSelection - 1, ControlsView.ROWS);
        if (input.takePress(Action.WALK_DOWN)) controlSelection = (controlSelection + 1) % ControlsView.ROWS;
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var at = pointer.get();
            int row = ControlsView.rowAt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), at.screenX(), at.screenY());
            if (row < 0) return;
            controlSelection = row;
        } else if (!input.takePress(Action.CONFIRM)) return;
        if (controlSelection == ControlsView.BACK) {
            back.run();
            input.suppressUntilRelease();
        } else if (controlSelection == ControlsView.DEFAULTS) {
            input.suppressUntilRelease();
            input.bindings().restoreDefaults();
            saveControls();
            controlNotice = "Default controls restored.";
        } else {
            input.beginKeyCapture();
            controlNotice = "Press a new key. Esc cancels.";
        }
    }

    private void saveControls() { input.bindings().save(Gdx.app.getPreferences("rogueknight-ui")); }

    private void updateDisplayOptions(Runnable back) {
        boolean confirming = displayOptions.pending();
        if (input.takeMenuBack()) {
            if (confirming) displayOptions.revert();
            else back.run();
            displaySelection = 0;
            input.suppressUntilRelease();
            audioProbe.interfaceCue(InterfaceCue.CANCEL, halfSpeed);
            return;
        }
        int rows = confirming ? 2 : 4;
        if (input.takePress(Action.WALK_UP)) displaySelection = Math.floorMod(displaySelection - 1, rows);
        if (input.takePress(Action.WALK_DOWN)) displaySelection = (displaySelection + 1) % rows;
        if (!confirming) {
            if (input.takePress(Action.WALK_LEFT)) adjustDisplay(-1);
            if (input.takePress(Action.WALK_RIGHT)) adjustDisplay(1);
        }
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var aim = pointer.get();
            int row = DisplayOptionsView.rowAt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(),
                aim.screenX(), aim.screenY(), confirming);
            if (row < 0) return;
            displaySelection = row;
        } else if (!input.takePress(Action.CONFIRM)) return;

        if (confirming) {
            if (displaySelection == 0) displayOptions.revert();
            else displayOptions.confirm();
            displaySelection = 0;
            input.suppressUntilRelease();
        } else if (displaySelection < 2) {
            adjustDisplay(1);
        } else if (displaySelection == 2) {
            if (displayOptions.preview()) {
                displaySelection = 0;
                input.suppressUntilRelease();
            }
        } else {
            back.run();
            input.suppressUntilRelease();
        }
    }

    private void adjustDisplay(int direction) {
        if (displaySelection == 0) displayOptions.toggleFullscreen();
        else if (displaySelection == 1) displayOptions.cycleResolution(direction);
    }

    private void updateVolumeOptions(Runnable back) {
        if (input.takeMenuBack()) {
            closeVolumeOptions(false, back);
            return;
        }

        if (input.takePress(Action.WALK_UP)) volumeOptions.move(-1);
        if (input.takePress(Action.WALK_DOWN)) volumeOptions.move(1);
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        var channels = Channel.values();
        var pointer = input.takeMenuClick();
        if (pointer.isPresent()) {
            var at = pointer.get();
            int row = VolumeOptionsView.rowAt(width, height, at.screenX(), at.screenY());
            if (row >= channels.length) {
                closeVolumeOptions(row == channels.length, back);
                return;
            }
            if (row >= 0) {
                volumeOptions.select(row);
                if (VolumeOptionsView.onTrack(width, at.screenX())) {
                    draggedVolume = channels[row];
                    previewVolume(channels[row], VolumeOptionsView.sliderValue(width, at.screenX()));
                } else audioProbe.preview(channels[row].previewBus());
            }
        }
        if (draggedVolume != null && input.menuPointerDown()) {
            input.aim().ifPresent(aim -> previewVolume(draggedVolume, VolumeOptionsView.sliderValue(width, aim.screenX())));
        } else draggedVolume = null;

        int row = volumeOptions.selected();
        if (row < channels.length) {
            var channel = channels[row];
            if (input.takePress(Action.WALK_LEFT)) previewVolume(channel, volumeOptions.value(channel) - 5);
            if (input.takePress(Action.WALK_RIGHT)) previewVolume(channel, volumeOptions.value(channel) + 5);
        }
        if (input.takePress(Action.CONFIRM)) {
            if (row < channels.length) audioProbe.preview(channels[row].previewBus());
            else closeVolumeOptions(row == channels.length, back);
        }
    }

    private void previewVolume(Channel channel, int value) {
        if (!volumeOptions.preview(channel, value)) return;
        long now = System.nanoTime();
        if (lastVolumePreview == 0 || now - lastVolumePreview >= 120_000_000L) {
            audioProbe.preview(channel.previewBus());
            lastVolumePreview = now;
        }
    }

    private void closeVolumeOptions(boolean apply, Runnable back) {
        audioProbe.stopPreview();
        if (apply) volumeOptions.apply();
        else volumeOptions.cancel();
        draggedVolume = null;
        input.suppressUntilRelease();
        back.run();
        audioProbe.interfaceCue(apply ? InterfaceCue.SELECT : InterfaceCue.CANCEL, halfSpeed);
    }

    private void openSlot(int slot, boolean creating) {
        var summary = slotRows.get(slot - 1);
        if (creating ? !TitleMenu.canCreate(summary) : !TitleMenu.canLoad(summary)) {
            audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
            return;
        }
        try {
            if (creating) {
                createSlot(slot, null);
                return;
            }
            var selected = slots.load(slot).orElseThrow(() -> new IOException("Slot no longer exists")).snapshot();
            if (!playable(selected.player())) {
                saveNotice = SaveNotice.UNAVAILABLE_LOCATION;
                return;
            }
            startSlot(slot, selected);
        } catch (IOException failure) {
            saveNotice = SaveNotice.failure(failure);
            audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
        }
    }

    private void saveActiveSlot(Shrine shrine) {
        var snapshot = playScreen.snapshot(shrine);
        if (activeSlot == 0 || snapshot == null) {
            playScreen.saveMessage(shrine == null ? "Cannot save right now" : "Cannot rest right now", false);
            audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
            return;
        }
        try {
            saveSnapshot(snapshot);
            if (shrine != null) playScreen.applyShrineRest(shrine);
            playScreen.saveMessage((shrine == null ? "Saved to slot " : "Rested and saved to slot ") + activeSlot, true);
            audioProbe.interfaceCue(InterfaceCue.SELECT, halfSpeed);
        } catch (IOException failure) {
            playScreen.saveMessage(shrine == null ? "Could not save slot " + activeSlot : "Shrine save failed", false);
            Gdx.app.error("Save", "Could not write slot " + activeSlot, failure);
            audioProbe.interfaceCue(InterfaceCue.FAILED, halfSpeed);
        }
    }

    private void saveSnapshot(SaveSnapshot snapshot) throws IOException {
        slots.write(activeSlot, snapshot);
        activeSave = snapshot;
        playScreen.autosave().saved();
        playScreen.manualSaveComplete();
        nextAutosaveAttempt = 0;
    }

    private boolean flushAutosave(boolean force) {
        if (activeSlot == 0 || playScreen == null || !playScreen.autosave().pending()) return true;
        long now = System.nanoTime();
        if (!force && nextAutosaveAttempt != 0 && now - nextAutosaveAttempt < 0) return false;
        try {
            if (playScreen.autosave().flush(() -> playScreen.autosaveSnapshot(activeSave),
                    snapshot -> slots.write(activeSlot, snapshot))) {
                playScreen.autosaveComplete();
                Gdx.app.log("Save", "Progress autosaved to slot " + activeSlot);
            }
            nextAutosaveAttempt = 0;
            return true;
        } catch (IOException failure) {
            nextAutosaveAttempt = now + 2_000_000_000L;
            playScreen.saveMessage("Autosave failed; will retry", false);
            Gdx.app.error("Save", "Could not autosave slot " + activeSlot, failure);
            return false;
        }
    }

    private void advanceSmokeTest() {
        switch (screens.route()) {
            case BOOT -> throw new IllegalStateException("Boot is handled by the loader");
            case TITLE -> {
                if (assets.room() == null) throw new IllegalStateException(assets.roomReport());
                screens.goTo(Route.PLAY);
            }
            case PLAY -> {
                if (++smokePasses == 2) {
                    Gdx.app.log("Rogueknight", "Desktop smoke test rendered boot, title and play twice.");
                    Gdx.app.exit();
                } else {
                    bootReady = false;
                    screens.goTo(Route.BOOT);
                }
            }
        }
    }

    public boolean windowCloseRequested() {
        if (smokeTest || playScreen == null) return true;
        if (!pauseMenu.open()) playScreen.updateDialogue();
        return flushAutosave(true);
    }

    public void windowFocused(boolean focused) {
        input.windowFocused(focused);
        if (focused && Gdx.input != null) input.resyncPhysical(Gdx.input::isKeyPressed, Gdx.input::isButtonPressed);
        if (prologue != null) {
            if (input.active()) prologue.resume();
            else prologue.pause();
        }
        if (!focused && !smokeTest && screens.route() == Route.PLAY && input.focus() != Focus.CINEMATIC
            && !playScreen.worldMapOpen()) pausePlay(false);
    }

    @Override
    public void pause() {
        if (!smokeTest) flushAutosave(true);
        input.lifecycleRunning(false);
        if (prologue != null) prologue.pause();
        if (!smokeTest && screens.route() == Route.PLAY && input.focus() != Focus.CINEMATIC
            && !playScreen.worldMapOpen()) pausePlay(false);
        screens.pause();
    }

    @Override
    public void resume() {
        input.lifecycleRunning(true);
        if (prologue != null && input.active()) prologue.resume();
        screens.resume();
    }

    @Override
    public void dispose() {
        if (volumeOptions != null) volumeOptions.cancel();
        if (!smokeTest) flushAutosave(true);
        input.clear();
        if (Gdx.input.getInputProcessor() == input) Gdx.input.setInputProcessor(null);
        try {
            try { closePrologue(); }
            finally { screens.close(); }
        } finally {
            if (audioProbe != null) audioProbe.dispose();
            if (assets != null) assets.dispose();
        }
    }
}

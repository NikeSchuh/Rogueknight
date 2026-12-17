package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.utils.Layout;
import io.github.nikeschuh.rogueknight.access.TextReveal;
import io.github.nikeschuh.rogueknight.input.KeyBindings;
import io.github.nikeschuh.rogueknight.input.KeyBindings.Control;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import io.github.nikeschuh.rogueknight.combat.CombatResources;
import io.github.nikeschuh.rogueknight.combat.HealingFlask;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator;
import io.github.nikeschuh.rogueknight.animation.RowanAnimator.Clip;
import io.github.nikeschuh.rogueknight.combat.ResourcePool;

import java.util.ArrayList;
import java.util.List;

/** Anchors HUD furniture to the edges of a screen-pixel viewport, not to the world. */
public final class CombatHud implements Disposable {
    private final Stage stage;
    private final KeyBindings bindings;
    private final Table choice;
    private final Table captions;
    private final Label caption;
    private final Label choiceQuestion;
    private double revealTime;
    private float lastTextScale = -1;
    private final Label tendFlame;
    private final Label bankEmbers;
    private final Table tendButton;
    private final Table bankButton;
    private final Table cancelButton;
    private final Table saveToast;
    private final Label saveText;
    private float saveSeconds;
    private final BossHudOverlay boss;
    private final Meter health;
    private final Meter focus;
    private final Meter stamina;
    private final Slot sword;
    private final Slot dodge;
    private final Slot flask;
    private final Label interact;
    private final Table prompt;
    private final Table tooltip;
    private final Label tooltipText;
    private final List<Slot> slots = new ArrayList<>();
    private final Vector2 mouse = new Vector2();
    private final Vector2 slotPoint = new Vector2();

    private static final class Slot {
        final Table actor;
        final Label cost;
        final Label key;
        final ActionMask mask;
        final String description;
        String reason = "";

        Slot(Table actor, Label key, Label cost, ActionMask mask, String description) {
            this.actor = actor;
            this.cost = cost;
            this.key = key;
            this.mask = mask;
            this.description = description;
        }

        void sync(RowanAnimator.ActionStatus status) {
            cost.setText(status.cost().stamina() + " STA");
            reason = status.locked() ? "Action locked" : switch (status.payment()) {
                case PAID -> "";
                case NOT_ENOUGH_STAMINA -> "Not enough stamina";
                case NOT_ENOUGH_FOCUS -> "Not enough focus";
                case NO_HEALTH -> "Rowan is down";
            };
            mask.update(status.lockFraction(), !status.locked() && !status.ready());
        }

        void sync(HealingFlask flask, ResourcePool health) {
            cost.setText(flask.charges() + "/" + flask.capacity());
            var status = flask.status(health);
            reason = switch (status) {
                case HEALED -> "";
                case COOLDOWN -> "Cooling down";
                case FULL_HEALTH -> "Health is full";
                case EMPTY -> "Out of charges";
                case DOWN -> "Rowan is down";
            };
            mask.update(flask.cooldownFraction(),
                status != HealingFlask.Status.HEALED && status != HealingFlask.Status.COOLDOWN);
        }
    }
    private record Meter(ResourceStrip strip, Label value) {
        void sync(ResourcePool pool) {
            var readout = ResourceReadout.from(pool);
            strip.update(readout.current(), readout.maximum());
            value.setText(readout.label());
        }
    }

    public CombatHud(Skin skin, Batch batch, TextureRegion pixel, KeyBindings bindings) {
        this.bindings = bindings;
        stage = new Stage(new ScreenViewport(), batch);

        var statsAnchor = anchor();
        statsAnchor.top().left().pad(18);
        var stats = new Table(skin);
        stats.setBackground("panel");
        stats.defaults().left();

        var portrait = new Stack();
        var inset = new Table();
        inset.add(new Image(skin.getDrawable("portrait"))).size(36);
        portrait.add(inset);
        portrait.add(new Image(skin.getDrawable("portrait-bezel")));
        stats.add(portrait).size(48).padRight(12);
        var meters = new Table(skin);
        health = meter(meters, skin, pixel, "Health", "C75447");
        focus = meter(meters, skin, pixel, "Focus", "6F9ED4");
        stamina = meter(meters, skin, pixel, "Stamina", "C1A35C");
        stats.add(meters);
        statsAnchor.add(stats);

        var hotbarAnchor = anchor();
        hotbarAnchor.bottom().left().pad(18);
        var hotbar = new Table(skin);
        sword = addSlot(hotbar, skin, pixel, "sword", bindings.label(Control.ATTACK) + " / LMB", "Short sword");
        dodge = addSlot(hotbar, skin, pixel, "dodge", bindings.label(Control.DODGE), "Dodge");
        flask = addSlot(hotbar, skin, pixel, "flask", bindings.label(Control.HEAL), "Healing flask (1 charge)");
        hotbarAnchor.add(hotbar);

        tooltip = new Table(skin);
        tooltip.setBackground("tooltip");
        tooltipText = new Label("", skin);
        tooltip.add(tooltipText);
        tooltip.setTouchable(Touchable.disabled);
        tooltip.setVisible(false);
        stage.addActor(tooltip);

        var promptAnchor = anchor();
        promptAnchor.bottom().padBottom(18);
        prompt = new Table(skin);
        prompt.setBackground("tooltip");
        interact = new Label("", skin);
        prompt.add(interact);
        promptAnchor.add(prompt);
        boss = new BossHudOverlay(stage, skin, pixel);
        var saveAnchor = anchor();
        saveAnchor.top().right().pad(18);
        saveToast = new Table(skin);
        saveToast.setBackground("tooltip");
        saveText = new Label("", skin);
        saveToast.add(saveText);
        saveToast.setVisible(false);
        saveAnchor.add(saveToast);

        var choiceAnchor = anchor();
        choice = new Table(skin);
        choice.setBackground("tooltip");
        choice.pad(20);
        choice.add(new Label("Ashwick brazier", skin)).colspan(2).padBottom(10).row();
        choiceQuestion = new Label("", skin);
        choiceQuestion.setWrap(true);
        choiceQuestion.setAlignment(Align.center);
        choice.add(choiceQuestion).colspan(2).width(390).height(43).padBottom(10).row();
        tendFlame = new Label("", skin);
        bankEmbers = new Label("", skin);
        tendButton = choiceButton(skin, tendFlame);
        bankButton = choiceButton(skin, bankEmbers);
        cancelButton = choiceButton(skin, new Label("Cancel (Esc)", skin));
        choice.add(tendButton).padRight(8);
        choice.add(bankButton).row();
        choice.add(cancelButton).colspan(2).padTop(10);
        choice.setVisible(false);
        choiceAnchor.add(choice);

        var captionAnchor = anchor();
        captionAnchor.bottom().right().pad(18).padBottom(55);
        captions = new Table(skin);
        captions.setBackground("tooltip");
        caption = new Label("", skin);
        captions.add(caption);
        captions.setVisible(false);
        captionAnchor.add(captions);
    }

    private static Table choiceButton(Skin skin, Label label) {
        var button = new Table(skin);
        button.setBackground("panel");
        button.add(label).pad(8, 12, 8, 12);
        return button;
    }

    public int choiceAt(int x, int y) {
        if (!choice.isVisible()) return -1;
        mouse.set(x, y);
        stage.screenToStageCoordinates(mouse);
        if (contains(tendButton, mouse)) return 0;
        if (contains(bankButton, mouse)) return 1;
        return contains(cancelButton, mouse) ? 2 : -1;
    }

    private boolean contains(Table table, Vector2 mousePosition) {
        table.stageToLocalCoordinates(slotPoint.set(mousePosition));
        return slotPoint.x >= 0 && slotPoint.y >= 0
            && slotPoint.x < table.getWidth() && slotPoint.y < table.getHeight();
    }

    private Meter meter(Table table, Skin skin, TextureRegion pixel, String name, String tint) {
        var strip = new ResourceStrip(skin.getDrawable("resource-frame"), pixel, tint);
        var value = new Label("", skin);
        table.add(new Label(name, skin)).left().width(65);
        table.add(strip).width(92).padRight(8);
        table.add(value).left().minWidth(72).row();
        return new Meter(strip, value);
    }

    private Slot addSlot(Table row, Skin skin, TextureRegion pixel, String icon, String key, String description) {
        var slot = new Table();
        var stack = new Stack();
        stack.add(new Image(skin.getDrawable("ability-socket")));
        var inset = new Table();
        inset.add(new Image(skin.getDrawable(icon))).size(20);
        stack.add(inset);
        var mask = new ActionMask(pixel);
        stack.add(mask);
        slot.add(stack).size(36).row();
        var keyLabel = new Label(key, skin);
        slot.add(keyLabel).padTop(3);
        slot.row();
        var cost = new Label("", skin);
        slot.add(cost);
        row.add(slot).bottom().minWidth(72).padRight(5);
        var entry = new Slot(slot, keyLabel, cost, mask, description);
        slots.add(entry);
        return entry;
    }

    private Table anchor() {
        var root = new Table();
        root.setTouchable(Touchable.disabled);
        root.setFillParent(true);
        stage.addActor(root);
        return root;
    }

    public void resize(int width, int height) {
        if (width > 0 && height > 0) stage.getViewport().update(width, height, true);
    }

    public void showNotice(String message, boolean success) {
        saveText.setText(message);
        if (success) saveText.setColor(0.78f, 0.94f, 0.78f, 1f);
        else saveText.setColor(1f, 0.63f, 0.54f, 1f);
        saveSeconds = 4;
    }

    public void draw(float delta, CombatResources resources, RowanAnimator rowan, HealingFlask healingFlask,
                     String interaction, boolean allowHover, BossHudModel bossModel, int choiceSelection, boolean readingVisible, float textScale, int charsPerSecond, String cue) {
        if (textScale != lastTextScale) {
            lastTextScale = textScale;
            invalidate(stage.getRoot());
        }
        captions.setVisible(cue != null);
        if (cue != null) caption.setText(cue);
        health.sync(resources.health());
        focus.sync(resources.focus());
        stamina.sync(resources.stamina());
        sword.sync(rowan.actionStatus(Clip.SLASH));
        dodge.sync(rowan.actionStatus(Clip.DODGE));
        flask.sync(healingFlask, resources.health());
        prompt.setVisible(interaction != null);
        if (interaction != null) interact.setText("[" + bindings.label(Control.INTERACT) + "] " + interaction);
        sword.key.setText(bindings.label(Control.ATTACK) + " / LMB");
        dodge.key.setText(bindings.label(Control.DODGE));
        flask.key.setText(bindings.label(Control.HEAL));
        stage.getViewport().apply();
        choice.setVisible(choiceSelection >= 0 && readingVisible);
        if (choiceSelection >= 0 && readingVisible) {
            choiceQuestion.setText(TextReveal.at("Leave a light for others, or bank it until dawn?", revealTime, charsPerSecond));
            revealTime += delta;
            tendFlame.setText(choiceSelection == 0 ? "> Keep the flame lit" : "Keep the flame lit");
            bankEmbers.setText(choiceSelection == 1 ? "> Bank the embers" : "Bank the embers");
            tendFlame.setColor(1f, choiceSelection == 0 ? 0.79f : 1f, choiceSelection == 0 ? 0.46f : 1f, 1f);
            bankEmbers.setColor(1f, choiceSelection == 1 ? 0.79f : 1f, choiceSelection == 1 ? 0.46f : 1f, 1f);
        } else if (choiceSelection < 0) revealTime = 0;
        saveToast.setVisible(saveSeconds > 0);
        saveSeconds = Math.max(0, saveSeconds - delta);
        stage.act(delta);
        updateTooltip(allowHover);
        boss.update(bossModel);
        stage.draw();
    }

    private static void invalidate(Actor actor) {
        if (actor instanceof Group group) for (Actor child : group.getChildren()) invalidate(child);
        if (actor instanceof Layout layout) layout.invalidateHierarchy();
    }

    private void updateTooltip(boolean allowHover) {
        tooltip.setVisible(false);
        if (!allowHover) return;
        mouse.set(Gdx.input.getX(), Gdx.input.getY());
        stage.screenToStageCoordinates(mouse);
        for (var slot : slots) {
            slot.actor.stageToLocalCoordinates(slotPoint.set(mouse));
            if (slotPoint.x < 0 || slotPoint.x >= slot.actor.getWidth()
                || slotPoint.y < 0 || slotPoint.y >= slot.actor.getHeight()) continue;
            tooltipText.setText(slot.reason.isEmpty() ? slot.description : slot.description + "  -  " + slot.reason);
            tooltip.pack();
            slot.actor.localToStageCoordinates(slotPoint.set(0, slot.actor.getHeight() + 8));
            tooltip.setPosition(Math.round(Math.min(slotPoint.x, stage.getWidth() - tooltip.getWidth() - 12)),
                Math.round(slotPoint.y));
            tooltip.setVisible(true);
            return;
        }
    }

    @Override public void dispose() { stage.dispose(); }
}

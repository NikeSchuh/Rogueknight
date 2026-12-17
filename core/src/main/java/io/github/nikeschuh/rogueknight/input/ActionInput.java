package io.github.nikeschuh.rogueknight.input;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class ActionInput extends InputAdapter {
    public enum Action {
        WALK_LEFT, WALK_RIGHT, WALK_UP, WALK_DOWN, AIM, INTERACT, ATTACK, DODGE, HEAL, QUICK_ONE, QUICK_TWO, QUICK_THREE, LONG_BOW, SACRED_BOLT, SPRING_SNARE, SAVE, JOURNAL, INVENTORY, INVENTORY_TAB, JOURNAL_TAB, TOGGLE_DAMAGE_NUMBERS, PAUSE, CONFIRM, MENU_CLICK, DELETE_SLOT, MENU_BACK, WORLD_MAP, MAP_ZOOM_IN, MAP_ZOOM_OUT
    }

    /** The topmost surface owns every physical press. A press never enters two action queues. */
    public enum Focus { GAMEPLAY, MENU, DIALOGUE, JOURNAL, INVENTORY, CINEMATIC, WORLD_MAP }

    /** Logical window mouse coordinates. Project them through the current world viewport. */
    public record Aim(int screenX, int screenY) {}

    private final KeyBindings bindings = new KeyBindings();
    private boolean capture;
    private Focus focus = Focus.GAMEPLAY;
    private Integer captured;
    private final Set<Integer> keys = new HashSet<>();
    private final Set<Integer> buttons = new HashSet<>();
    private final Set<Integer> suppressedKeys = new HashSet<>();
    private final Set<Integer> suppressedButtons = new HashSet<>();
    private final EnumMap<Action, Integer> held = new EnumMap<>(Action.class);
    private final EnumSet<Action> pressed = EnumSet.noneOf(Action.class);
    private Aim aim;
    private Aim menuClick;
    private float dialogueScroll;
    private float mapScroll;
    private boolean focused = true;
    private boolean running = true;

    public Focus focus() { return focus; }

    public void focus(Focus next) {
        if (next == focus) return;
        capture = false;
        captured = null;
        suppressUntilRelease();
        focus = next;
    }

    /** On window refocus, a release may have happened outside our window. */
    public void resyncPhysical(java.util.function.IntPredicate keyDown, java.util.function.IntPredicate mouseDown) {
        suppressedKeys.removeIf(key -> !keyDown.test(key));
        suppressedButtons.removeIf(button -> !mouseDown.test(button));
    }

    public KeyBindings bindings() { return bindings; }
    public boolean capturingKey() { return capture; }

    public void beginKeyCapture() {
        suppressUntilRelease();
        captured = null;
        capture = true;
    }

    public Optional<Integer> takeCapturedKey() {
        var key = captured;
        captured = null;
        return Optional.ofNullable(key);
    }

    public void endKeyCapture() {
        capture = false;
        captured = null;
        suppressUntilRelease();
    }

    public boolean takeMenuBack() { return takePress(Action.MENU_BACK); }

    public boolean active() { return focused && running; }
    public boolean held(Action action) { return action == Action.AIM ? aim != null : held.containsKey(action); }
    public boolean takePress(Action action) { return pressed.remove(action); }
    public boolean menuPointerDown() { return buttons.contains(Input.Buttons.LEFT); }

    public Optional<Aim> takeMenuClick() {
        return focus != Focus.GAMEPLAY && takePress(Action.MENU_CLICK) ? Optional.ofNullable(menuClick) : Optional.empty();
    }

    public Optional<Aim> aim() { return Optional.ofNullable(aim); }
    public int walkX() { return focus == Focus.GAMEPLAY ? axis(Action.WALK_LEFT, Action.WALK_RIGHT) : 0; }
    public int walkY() { return focus == Focus.GAMEPLAY ? axis(Action.WALK_DOWN, Action.WALK_UP) : 0; }

    public void windowFocused(boolean value) {
        focused = value;
        if (!value) { captured = null; suppressUntilRelease(); }
    }

    public void lifecycleRunning(boolean value) {
        running = value;
        if (!value) { captured = null; suppressUntilRelease(); }
    }

    /** Screen changes invalidate actions, but a held physical control must be released first. */
    public void suppressUntilRelease() {
        suppressedKeys.addAll(keys);
        suppressedButtons.addAll(buttons);
        resetActive();
    }

    public void clear() {
        suppressedKeys.clear();
        suppressedButtons.clear();
        captured = null;
        resetActive();
    }

    private void resetActive() {
        keys.clear();
        buttons.clear();
        held.clear();
        pressed.clear();
        aim = null;
        menuClick = null;
        dialogueScroll = 0;
        mapScroll = 0;
    }

    public void clearPresses() { pressed.clear(); dialogueScroll = 0; mapScroll = 0; }

    @Override public boolean scrolled(float amountX, float amountY) {
        if (!active()) return false;
        if (focus == Focus.DIALOGUE) dialogueScroll += amountY;
        else if (focus == Focus.WORLD_MAP) mapScroll += amountY;
        else return false;
        return true;
    }

    public int takeMapScroll() {
        int steps = (int) Math.copySign(Math.ceil(Math.abs(mapScroll)), mapScroll);
        mapScroll = 0;
        return steps;
    }

    public int takeDialogueScroll() {
        int steps = (int) Math.copySign(Math.ceil(Math.abs(dialogueScroll)), dialogueScroll);
        dialogueScroll = 0;
        return steps;
    }

    @Override public boolean keyDown(int code) {
        if (!active()) return false;
        if (suppressedKeys.contains(code)) return true;
        if (capture) {
            if (keys.add(code) && captured == null) captured = code;
            return true;
        }
        // Keep even unmapped presses fenced until release if focus moves under the finger.
        var action = binding(code);
        boolean fresh = keys.add(code);
        if (fresh && action != null) press(action);
        return action != null || focus != Focus.GAMEPLAY;
    }

    @Override public boolean keyUp(int code) {
        if (suppressedKeys.remove(code)) return true;
        if (!keys.remove(code)) return false;
        var action = binding(code);
        if (!capture && action != null) release(action);
        return true;
    }

    @Override public boolean mouseMoved(int x, int y) {
        if (!active()) return false;
        aim = new Aim(x, y);
        return true;
    }

    @Override public boolean touchDragged(int x, int y, int pointer) {
        return pointer == 0 && mouseMoved(x, y);
    }

    @Override public boolean touchDown(int x, int y, int pointer, int button) {
        if (!active() || pointer != 0 || !mouseMoved(x, y) || button != Input.Buttons.LEFT) return false;
        if (!suppressedButtons.contains(button) && buttons.add(button) && !capture) {
            if (focus == Focus.GAMEPLAY) press(Action.ATTACK);
            else if (focus != Focus.CINEMATIC) {
                menuClick = aim;
                press(Action.MENU_CLICK);
            }
        }
        return true;
    }

    @Override public boolean touchUp(int x, int y, int pointer, int button) {
        if (pointer != 0 || button != Input.Buttons.LEFT) return false;
        if (!suppressedButtons.remove(button) && buttons.remove(button)) {
            release(focus == Focus.GAMEPLAY ? Action.ATTACK : Action.MENU_CLICK);
        }
        return true;
    }

    @Override public boolean touchCancelled(int x, int y, int pointer, int button) {
        return touchUp(x, y, pointer, button);
    }

    private int axis(Action negative, Action positive) {
        return (held(positive) ? 1 : 0) - (held(negative) ? 1 : 0);
    }

    private void press(Action action) {
        if (held.merge(action, 1, Integer::sum) == 1) pressed.add(action);
    }

    private void release(Action action) {
        held.computeIfPresent(action, (key, count) -> count == 1 ? null : count - 1);
    }

    private Action binding(int code) {
        var mapped = switch (code) {
            case Input.Keys.LEFT -> Action.WALK_LEFT;
            case Input.Keys.RIGHT -> Action.WALK_RIGHT;
            case Input.Keys.UP -> Action.WALK_UP;
            case Input.Keys.DOWN -> Action.WALK_DOWN;
            default -> bindings.action(code);
        };
        if (focus == Focus.GAMEPLAY) return mapped;
        if (focus == Focus.CINEMATIC) return null;
        if (code == Input.Keys.ESCAPE || mapped == Action.PAUSE) return Action.MENU_BACK;
        if (focus == Focus.JOURNAL && code == Input.Keys.TAB) return Action.JOURNAL_TAB;
        if (focus == Focus.INVENTORY && code == Input.Keys.TAB && mapped != Action.INVENTORY) return Action.INVENTORY_TAB;
        if (code == Input.Keys.ENTER) return Action.CONFIRM;
        if (focus == Focus.WORLD_MAP) {
            if (mapped == Action.WORLD_MAP) return mapped;
            if (code == Input.Keys.EQUALS || code == Input.Keys.PLUS) return Action.MAP_ZOOM_IN;
            if (code == Input.Keys.MINUS) return Action.MAP_ZOOM_OUT;
        }
        if (code == Input.Keys.FORWARD_DEL && (focus == Focus.MENU || focus == Focus.INVENTORY)) return Action.DELETE_SLOT;
        if (mapped == null) return null;
        return switch (mapped) {
            case WALK_LEFT, WALK_RIGHT, WALK_UP, WALK_DOWN -> mapped;
            case SAVE -> focus == Focus.MENU ? Action.SAVE : null;
            case JOURNAL -> focus == Focus.JOURNAL ? Action.JOURNAL : null;
            case INVENTORY -> focus == Focus.INVENTORY ? Action.INVENTORY : null;
            case WORLD_MAP -> focus == Focus.MENU ? Action.WORLD_MAP : null;
            default -> null;
        };
    }
}

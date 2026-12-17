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
        WALK_LEFT, WALK_RIGHT, WALK_UP, WALK_DOWN, AIM, INTERACT, ATTACK, DODGE, HEAL, SAVE, TOGGLE_DAMAGE_NUMBERS, PAUSE, CONFIRM, MENU_CLICK, DELETE_SLOT, MENU_BACK
    }

    /** Logical window mouse coordinates. Project them through the current world viewport. */
    public record Aim(int screenX, int screenY) {}

    private final KeyBindings bindings = new KeyBindings();
    private boolean capture;
    private Integer captured;
    private final Set<Integer> keys = new HashSet<>();
    private final Set<Integer> buttons = new HashSet<>();
    private final Set<Integer> suppressedKeys = new HashSet<>();
    private final Set<Integer> suppressedButtons = new HashSet<>();
    private final EnumMap<Action, Integer> held = new EnumMap<>(Action.class);
    private final EnumSet<Action> pressed = EnumSet.noneOf(Action.class);
    private Aim aim;
    private Aim menuClick;
    private boolean focused = true;
    private boolean running = true;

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

    public boolean takeMenuBack() { return takePress(Action.MENU_BACK) | takePress(Action.PAUSE); }

    public boolean active() { return focused && running; }
    public boolean held(Action action) { return action == Action.AIM ? aim != null : held.containsKey(action); }
    public boolean takePress(Action action) { return pressed.remove(action); }
    public boolean menuPointerDown() { return buttons.contains(Input.Buttons.LEFT); }

    public Optional<Aim> takeMenuClick() {
        return takePress(Action.MENU_CLICK) ? Optional.ofNullable(menuClick) : Optional.empty();
    }

    public Optional<Aim> aim() { return Optional.ofNullable(aim); }
    public int walkX() { return axis(Action.WALK_LEFT, Action.WALK_RIGHT); }
    public int walkY() { return axis(Action.WALK_DOWN, Action.WALK_UP); }

    public void windowFocused(boolean value) {
        focused = value;
        if (!value) clear();
    }

    public void lifecycleRunning(boolean value) {
        running = value;
        if (!value) clear();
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
    }

    public void clearPresses() { pressed.clear(); }

    @Override public boolean keyDown(int code) {
        if (!active()) return false;
        if (suppressedKeys.contains(code)) return true;
        if (capture) {
            if (keys.add(code) && captured == null) captured = code;
            return true;
        }
        var action = binding(code);
        if (action == null && code != Input.Keys.ESCAPE) return false;
        if (keys.add(code)) {
            if (action != null) press(action);
            if (code == Input.Keys.ESCAPE) pressed.add(Action.MENU_BACK);
        }
        return true;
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
        if (!suppressedButtons.contains(button) && buttons.add(button)) {
            press(Action.ATTACK);
            menuClick = aim;
            press(Action.MENU_CLICK);
        }
        return true;
    }

    @Override public boolean touchUp(int x, int y, int pointer, int button) {
        if (pointer != 0 || button != Input.Buttons.LEFT) return false;
        if (!suppressedButtons.remove(button) && buttons.remove(button)) {
            release(Action.ATTACK);
            release(Action.MENU_CLICK);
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
        return switch (code) {
            case Input.Keys.LEFT -> Action.WALK_LEFT;
            case Input.Keys.RIGHT -> Action.WALK_RIGHT;
            case Input.Keys.UP -> Action.WALK_UP;
            case Input.Keys.DOWN -> Action.WALK_DOWN;
            case Input.Keys.ENTER -> Action.CONFIRM;
            case Input.Keys.FORWARD_DEL -> Action.DELETE_SLOT;
            default -> bindings.action(code);
        };
    }
}

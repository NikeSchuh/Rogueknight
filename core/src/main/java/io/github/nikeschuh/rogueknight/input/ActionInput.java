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
        WALK_LEFT, WALK_RIGHT, WALK_UP, WALK_DOWN, AIM, INTERACT, ATTACK, DODGE, PAUSE, CONFIRM
    }

    /** Logical window mouse coordinates. Project them through the current world viewport. */
    public record Aim(int screenX, int screenY) {}

    private final Set<Integer> keys = new HashSet<>();
    private final Set<Integer> buttons = new HashSet<>();
    private final EnumMap<Action, Integer> held = new EnumMap<>(Action.class);
    private final EnumSet<Action> pressed = EnumSet.noneOf(Action.class);
    private Aim aim;
    private boolean focused = true;
    private boolean running = true;

    public boolean active() { return focused && running; }
    public boolean held(Action action) { return action == Action.AIM ? aim != null : held.containsKey(action); }
    public boolean takePress(Action action) { return pressed.remove(action); }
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

    public void clear() {
        keys.clear();
        buttons.clear();
        held.clear();
        pressed.clear();
        aim = null;
    }

    public void clearPresses() { pressed.clear(); }

    @Override public boolean keyDown(int code) {
        var action = binding(code);
        if (!active() || action == null) return false;
        if (keys.add(code)) press(action);
        return true;
    }

    @Override public boolean keyUp(int code) {
        var action = binding(code);
        if (action == null) return false;
        if (keys.remove(code)) release(action);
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
        if (buttons.add(button)) press(Action.ATTACK);
        return true;
    }

    @Override public boolean touchUp(int x, int y, int pointer, int button) {
        if (pointer != 0 || button != Input.Buttons.LEFT) return false;
        if (buttons.remove(button)) release(Action.ATTACK);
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
            case Input.Keys.A, Input.Keys.LEFT -> Action.WALK_LEFT;
            case Input.Keys.D, Input.Keys.RIGHT -> Action.WALK_RIGHT;
            case Input.Keys.W, Input.Keys.UP -> Action.WALK_UP;
            case Input.Keys.S, Input.Keys.DOWN -> Action.WALK_DOWN;
            case Input.Keys.E -> Action.INTERACT;
            case Input.Keys.J -> Action.ATTACK;
            case Input.Keys.SPACE -> Action.DODGE;
            case Input.Keys.ESCAPE -> Action.PAUSE;
            case Input.Keys.ENTER -> Action.CONFIRM;
            default -> null;
        };
    }
}

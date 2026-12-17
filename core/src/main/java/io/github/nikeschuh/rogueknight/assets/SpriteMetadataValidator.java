package io.github.nikeschuh.rogueknight.assets;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

import java.util.ArrayList;
import java.util.List;

/** Validates authored clip data without loading a texture or creating a graphics context. */
public final class SpriteMetadataValidator {
    private static final List<String> FACINGS = List.of("south", "west", "north");

    public record AtlasBounds(int x, int y, int width, int height, int pageWidth, int pageHeight,
                              boolean rotatedOrTrimmed) {}
    private record EventFrame(int index, String event) {}

    private SpriteMetadataValidator() {}

    public static List<String> validate(String json, AtlasBounds bounds, boolean attack) {
        return validate(json, bounds, attack, null);
    }

    /** Named three-frame action with a single contact at index one in every authored row. */
    public static List<String> validateAction(String json, AtlasBounds bounds, String event) {
        if (event == null || event.isBlank()) throw new IllegalArgumentException("Expected action event");
        return validate(json, bounds, true, event);
    }

    private static List<String> validate(String json, AtlasBounds bounds, boolean attack, String actionEvent) {
        var errors = new ArrayList<String>();
        checkBounds(bounds, errors);

        final JsonValue clip;
        try {
            clip = new JsonReader().parse(json);
        } catch (SerializationException error) {
            errors.add("clip is not valid JSON: " + error.getMessage());
            return List.copyOf(errors);
        }
        if (clip == null || !clip.isObject()) {
            errors.add("clip must be a JSON object");
            return List.copyOf(errors);
        }
        if (!integerBetween(clip.get("version"), 1, 1)) errors.add("version must be 1");
        var size = clip.get("cellSize");
        if (!integerBetween(size, 32, 32) && !integerBetween(size, 64, 64)) {
            errors.add("cellSize must be 32 or 64");
            return List.copyOf(errors);
        }

        int cell = size.asInt();
        var loop = clip.get("loop");
        if (loop == null || !loop.isBoolean()) errors.add("loop must be a boolean");
        else if (attack && loop.asBoolean()) errors.add("an attack clip must not loop");

        if (bounds.width() < cell || bounds.width() % cell != 0 || bounds.height() != 3 * cell) {
            errors.add("atlas region must contain whole cells in exactly three facing rows");
        }
        if (!validPoint(clip.get("pivot"), cell)) errors.add("pivot must be an in-cell [x, y] integer pair");

        var rows = clip.get("rows");
        if (rows == null || !rows.isObject()) {
            errors.add("rows must be an object containing south, west, and north");
            return List.copyOf(errors);
        }
        var actualFacings = new ArrayList<String>();
        for (var row : rows) actualFacings.add(row.name());
        if (!actualFacings.equals(FACINGS)) {
            errors.add("facing rows must be south, west, north in that order; east is mirrored");
        }

        List<EventFrame> firstEvents = null;
        for (var facing : FACINGS) {
            var row = rows.get(facing);
            if (row == null || !row.isArray() || row.size == 0) {
                errors.add("rows." + facing + " must be a non-empty frame array");
                continue;
            }
            var events = validateFrames(row, facing, cell, bounds.width() / cell, errors);
            if (attack && cell == 32 && (row.size != 3 || events.size() != 1 || events.get(0).index() != 1)) {
                errors.add("rows." + facing + " ordinary attack must have three frames and one event at index 1");
            } else if (attack && cell == 64 && events.isEmpty()) {
                errors.add("rows." + facing + " boss attack must declare an event frame");
            } else if (!attack && !events.isEmpty()) {
                boolean travelFootfalls = cell == 32 && row.size == 4 && loop != null
                    && loop.isBoolean() && loop.asBoolean()
                    && events.equals(List.of(new EventFrame(1, "footfall"), new EventFrame(3, "footfall")));
                if (!travelFootfalls) errors.add("rows." + facing + " has invalid non-attack events");
            }
            if (actionEvent != null && !events.equals(List.of(new EventFrame(1, actionEvent)))) {
                errors.add("rows." + facing + " requires " + actionEvent + " at index 1");
            }
            if (firstEvents == null) firstEvents = events;
            else if (!firstEvents.equals(events)) errors.add("rows." + facing + " events differ from the first facing");
        }
        return List.copyOf(errors);
    }

    private static void checkBounds(AtlasBounds b, List<String> errors) {
        if (b.rotatedOrTrimmed()) errors.add("atlas region must not be rotated or trimmed");
        if (b.x() < 0 || b.y() < 0 || b.width() <= 0 || b.height() <= 0
            || (long) b.x() + b.width() > b.pageWidth() || (long) b.y() + b.height() > b.pageHeight()) {
            errors.add("atlas region exceeds its page bounds");
        }
    }

    private static List<EventFrame> validateFrames(JsonValue row, String facing, int cell,
                                                    int columns, List<String> errors) {
        var events = new ArrayList<EventFrame>();
        int index = 0;
        for (var frame : row) {
            int frameIndex = index++;
            String where = "rows." + facing + "[" + frameIndex + "]";
            if (!frame.isObject()) {
                errors.add(where + " must be an object");
                continue;
            }
            if (!integerBetween(frame.get("column"), 0, columns - 1)) {
                errors.add(where + ".column is outside the atlas region");
            }
            if (!integerBetween(frame.get("durationMs"), 1, Integer.MAX_VALUE)) {
                errors.add(where + ".durationMs must be a positive integer");
            }
            var anchors = frame.get("anchors");
            if (anchors == null || !anchors.isObject()) errors.add(where + ".anchors must be an object");
            else for (var anchor : anchors) {
                if (!validPoint(anchor, cell)) {
                    errors.add(where + ".anchors." + anchor.name() + " must be an in-cell [x, y] integer pair");
                }
            }

            var event = frame.get("event");
            if (event != null) {
                if (!event.isString() || event.asString().isBlank()) {
                    errors.add(where + ".event must be a non-empty string");
                } else events.add(new EventFrame(frameIndex, event.asString()));
            }
        }
        return events;
    }

    private static boolean validPoint(JsonValue value, int cell) {
        return value != null && value.isArray() && value.size == 2
            && integerBetween(value.get(0), 0, cell) && integerBetween(value.get(1), 0, cell);
    }

    private static boolean integerBetween(JsonValue value, int min, int max) {
        return value != null && value.isLong() && value.asLong() >= min && value.asLong() <= max;
    }
}

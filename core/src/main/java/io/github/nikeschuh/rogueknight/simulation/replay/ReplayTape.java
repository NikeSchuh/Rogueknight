package io.github.nikeschuh.rogueknight.simulation.replay;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.ArrayList;
import java.util.List;

/** Versioned replay with one action input per fixed simulation tick. */
public record ReplayTape(long seed, List<Input> inputs) {
    public ReplayTape {
        inputs = List.copyOf(inputs);
    }

    public record Input(int x, int y, boolean attackPressed) {
        public Input {
            if (x < -1 || x > 1 || y < -1 || y > 1) {
                throw new IllegalArgumentException("Movement inputs must be -1, 0, or 1");
            }
        }
    }

    public String toJson() {
        var out = new StringBuilder("{\n  \"version\": 1,\n  \"seed\": ").append(seed)
            .append(",\n  \"inputs\": [\n");
        for (int i = 0; i < inputs.size(); i++) {
            var input = inputs.get(i);
            if (i > 0) out.append(",\n");
            out.append("    {\"x\": ").append(input.x()).append(", \"y\": ").append(input.y())
                .append(", \"attackPressed\": ").append(input.attackPressed()).append('}');
        }
        return out.append("\n  ]\n}\n").toString();
    }

    public static ReplayTape fromJson(String json) {
        var value = new JsonReader().parse(json);
        if (value == null || !value.isObject() || integer(value.get("version"), "version") != 1) {
            throw new IllegalArgumentException("Expected version 1 replay");
        }
        long seed = integer(value.get("seed"), "seed");
        var rows = value.get("inputs");
        if (rows == null || !rows.isArray()) throw new IllegalArgumentException("inputs must be an array");

        var inputs = new ArrayList<Input>();
        for (var row : rows) {
            var label = "inputs[" + inputs.size() + "]";
            if (!row.isObject()) throw new IllegalArgumentException(label + " must be an object");
            var attack = row.get("attackPressed");
            if (attack == null || !attack.isBoolean()) throw new IllegalArgumentException(label + ".attackPressed must be a boolean");
            long x = integer(row.get("x"), label + ".x");
            long y = integer(row.get("y"), label + ".y");
            if (x < -1 || x > 1 || y < -1 || y > 1) throw new IllegalArgumentException(label + " axes must be -1, 0, or 1");
            inputs.add(new Input((int) x, (int) y, attack.asBoolean()));
        }
        return new ReplayTape(seed, inputs);
    }

    private static long integer(JsonValue value, String field) {
        if (value == null || !value.isLong()) throw new IllegalArgumentException(field + " must be an integer");
        return value.asLong();
    }
}

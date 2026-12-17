package io.github.nikeschuh.rogueknight.animation;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator;
import io.github.nikeschuh.rogueknight.assets.SpriteMetadataValidator.AtlasBounds;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Authored actor sheet data; no textures or GL context required to validate and read it. */
public final class ActorClipData {
    public record Point(int x, int y) {}
    public record Frame(int column, Map<String, Point> anchors) {
        public Frame {
            anchors = Map.copyOf(anchors);
        }
    }

    private record Row(AnimationClip clip, List<Frame> frames) {}

    private final int cellSize;
    private final Point pivot;
    private final Map<ActorFacing, Row> rows;

    private ActorClipData(int cellSize, Point pivot, Map<ActorFacing, Row> rows) {
        this.cellSize = cellSize;
        this.pivot = pivot;
        this.rows = Map.copyOf(rows);
    }

    public static ActorClipData parseLoop(String source, String json, int width, int height, int frameCount) {
        return parse(source, json, width, height, frameCount, true, false);
    }

    public static ActorClipData parseSlash(String source, String json, int width, int height) {
        return parse(source, json, width, height, 3, false, true);
    }

    public static ActorClipData parseReaction(String source, String json, int width, int height, ReactionPlayer.Kind kind) {
        return parse(source, json, width, height, kind.frames(), false, false);
    }

    private static ActorClipData parse(String source, String json, int width, int height, int frameCount,
                                       boolean expectedLoop, boolean slash) {
        var errors = SpriteMetadataValidator.validate(json, new AtlasBounds(0, 0, width, height, width, height, false), slash);
        if (!errors.isEmpty()) throw new IllegalArgumentException(source + ": " + String.join("; ", errors));
        var parsed = new JsonReader().parse(json);
        int size = parsed.getInt("cellSize");
        boolean looping = parsed.getBoolean("loop");
        if (size != 32 || looping != expectedLoop || width != Math.multiplyExact(size, frameCount)) {
            throw new IllegalArgumentException(source + ": expected a " + (expectedLoop ? "looping" : "one-shot")
                + " 32 px sheet with " + frameCount + " columns");
        }

        var rows = new EnumMap<ActorFacing, Row>(ActorFacing.class);
        var allRows = parsed.get("rows");
        for (ActorFacing facing : List.of(ActorFacing.SOUTH, ActorFacing.WEST, ActorFacing.NORTH)) {
            var name = switch (facing) {
                case SOUTH -> "south";
                case WEST -> "west";
                case NORTH -> "north";
                case EAST -> throw new IllegalStateException("East has no authored row");
            };
            var authored = allRows.get(name);
            if (authored.size != frameCount) {
                throw new IllegalArgumentException(source + ": " + name + " must have " + frameCount + " frames");
            }
            var frames = new ArrayList<Frame>();
            var timings = new ArrayList<AnimationClip.Frame>();
            for (var entry : authored) {
                var anchors = new HashMap<String, Point>();
                for (var anchor : entry.get("anchors")) anchors.put(anchor.name(), point(anchor));
                String event = entry.getString("event", null);
                if (slash && !anchors.containsKey("weapon")) {
                    throw new IllegalArgumentException(source + ": missing weapon anchor in " + name + " frame " + frames.size());
                }
                if (event != null && !(expectedLoop && frameCount == 4 && ActorLocomotion.FOOTFALL.equals(event))
                    && (!SwordSwing.CONTACT_EVENT.equals(event) || !anchors.containsKey("bladeContact"))) {
                    throw new IllegalArgumentException(source + ": " + name + " cut requires blade-contact and a bladeContact anchor");
                }
                frames.add(new Frame(entry.getInt("column"), anchors));
                timings.add(new AnimationClip.Frame(entry.getInt("durationMs"), event));
            }
            rows.put(facing, new Row(new AnimationClip(timings, looping), List.copyOf(frames)));
        }
        return new ActorClipData(size, point(parsed.get("pivot")), rows);
    }

    private static Point point(JsonValue p) { return new Point(p.getInt(0), p.getInt(1)); }

    private Point orient(Point p, ActorFacing facing) {
        return new Point(facing.mirrored() ? cellSize - p.x() : p.x(), cellSize - p.y());
    }

    public int cellSize() { return cellSize; }
    public Point pivot(ActorFacing facing) { return orient(pivot, facing); }
    public AnimationClip clip(ActorFacing facing) { return rows.get(facing.authored()).clip(); }
    public int column(ActorFacing facing, int index) { return rows.get(facing.authored()).frames().get(index).column(); }

    /** Returns the facing-correct anchor in cell-local libGDX (y-up) coordinates. */
    public Point anchor(ActorFacing facing, int index, String name) {
        var anchor = rows.get(facing.authored()).frames().get(index).anchors().get(name);
        if (anchor == null) throw new IllegalArgumentException("Frame does not declare anchor: " + name);
        return orient(anchor, facing);
    }
}

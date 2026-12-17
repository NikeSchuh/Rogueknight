package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Declarative 60 Hz timeline. Timed ranges are half-open: start is visible and end is not. */
public record CutsceneTimeline(ContentId id, int durationTicks, List<Backdrop> backdrops,
                               List<SpriteClip> sprites, List<CameraHold> camera,
                               List<Caption> captions, List<AudioCue> audio,
                               List<Integer> advanceTicks, StoryCue storyCue) {
    public static final int TICKS_PER_SECOND = 60;
    public static final int WIDTH = 320;
    public static final int HEIGHT = 180;

    public interface Timed {
        Span span();
    }

    public record Span(int start, int end) {
        public Span {
            if (start < 0 || end <= start) throw new IllegalArgumentException("Invalid timeline span: " + start + ".." + end);
        }

        public boolean contains(int tick) { return start <= tick && tick < end; }
    }

    public record Backdrop(Span span, String asset, int x, int y) implements Timed {
        public Backdrop { image(asset); }
    }

    public record CameraHold(Span span, int centerX, int centerY) implements Timed {}

    public record Caption(Span span, String text) implements Timed {
        public Caption {
            if (text == null || text.isBlank()) throw new IllegalArgumentException("Caption must not be blank");
        }
    }

    /** A narrative checkpoint, not a side effect. Its flags are committed only when playback ends. */
    public record StoryCue(int tick, List<ContentId> endFlags) {
        public StoryCue {
            if (tick < 0) throw new IllegalArgumentException("Invalid story cue tick");
            endFlags = List.copyOf(endFlags);
            if (endFlags.stream().anyMatch(flag -> !flag.value().contains(":flag/"))
                || endFlags.stream().distinct().count() != endFlags.size()) {
                throw new IllegalArgumentException("Story cue needs distinct flag IDs");
            }
        }
    }

    public record AudioCue(int tick, String asset, float gain) {
        public AudioCue {
            path(asset, List.of(".wav", ".ogg", ".mp3"));
            if (tick < 0 || !Float.isFinite(gain) || gain < 0 || gain > 1)
                throw new IllegalArgumentException("Invalid audio cue at tick " + tick);
        }
    }

    public record Frame(int column, int durationTicks) {
        public Frame {
            if (column < 0 || durationTicks < 1) throw new IllegalArgumentException("Invalid sprite frame " + column);
        }
    }

    /** At most one loop is authored per track entry; one-shots hold the last frame for the rest of the span. */
    public record SpriteClip(Span span, String asset, int x, int y, int width, int height,
                             int row, int pivotX, int pivotY, boolean looping, List<Frame> frames) implements Timed {
        public SpriteClip {
            image(asset);
            if (width <= 0 || height <= 0 || row < 0 || pivotX < 0 || pivotX > width || pivotY < 0 || pivotY > height)
                throw new IllegalArgumentException("Invalid clip dimensions, row, or pivot: " + asset);
            frames = List.copyOf(frames);
            if (frames.isEmpty()) throw new IllegalArgumentException("Empty clip: " + asset);
        }

        public Frame frameAt(int tick) {
            if (!span.contains(tick)) throw new IllegalArgumentException("Tick outside sprite span");
            long elapsed = tick - span.start;
            if (looping) {
                long cycle = 0;
                for (Frame frame : frames) cycle += frame.durationTicks;
                elapsed %= cycle;
            }
            for (Frame frame : frames) {
                if (elapsed < frame.durationTicks) return frame;
                elapsed -= frame.durationTicks;
            }
            return frames.get(frames.size() - 1);
        }
    }

    public record View(int tick, Backdrop backdrop, List<SpriteClip> sprites, CameraHold camera, Caption caption) {}

    public CutsceneTimeline(ContentId id, int durationTicks, List<Backdrop> backdrops,
                            List<SpriteClip> sprites, List<CameraHold> camera,
                            List<Caption> captions, List<AudioCue> audio) {
        this(id, durationTicks, backdrops, sprites, camera, captions, audio, List.of(), null);
    }

    public CutsceneTimeline {
        Objects.requireNonNull(id, "id");
        if (durationTicks <= 0 || durationTicks > 60 * 60 * TICKS_PER_SECOND)
            throw new IllegalArgumentException("Timeline duration must be between one tick and one hour");
        backdrops = track(backdrops, durationTicks, "backdrop");
        camera = track(camera, durationTicks, "camera");
        captions = track(captions, durationTicks, "caption");
        sprites = List.copyOf(sprites); // preserve authored draw order
        for (SpriteClip clip : sprites) span(clip, durationTicks, "sprite");
        var sortedAudio = new ArrayList<>(audio);
        sortedAudio.sort(Comparator.comparingInt(AudioCue::tick)); // same-tick order remains authored
        for (AudioCue cue : sortedAudio) {
            if (cue.tick >= durationTicks) throw new IllegalArgumentException("Audio cue after timeline end: " + cue.tick);
        }
        audio = List.copyOf(sortedAudio);
        advanceTicks = List.copyOf(advanceTicks);
        int previous = 0;
        for (int tick : advanceTicks) {
            if (tick <= previous || tick >= durationTicks)
                throw new IllegalArgumentException("Advance ticks must be increasing and inside the timeline: " + tick);
            previous = tick;
        }
        if (storyCue != null && storyCue.tick() >= durationTicks)
            throw new IllegalArgumentException("Story cue after timeline end: " + storyCue.tick());
        if (storyCue != null && storyCue.endFlags().contains(CutsceneEndState.receiptFor(id)))
            throw new IllegalArgumentException("Story cue cannot write its own completion receipt");
    }

    public View view(int tick) {
        if (tick < 0 || tick >= durationTicks) throw new IllegalArgumentException("Tick out of timeline");
        return new View(tick, at(backdrops, tick), sprites.stream().filter(s -> s.span.contains(tick)).toList(),
            at(camera, tick), at(captions, tick));
    }

    private static <T extends Timed> List<T> track(List<T> entries, int max, String track) {
        var sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparingInt(t -> t.span().start));
        int end = 0;
        for (T entry : sorted) {
            span(entry, max, track);
            if (entry.span().start < end) throw new IllegalArgumentException("Overlapping " + track + " spans");
            end = entry.span().end;
        }
        return List.copyOf(sorted);
    }

    private static void span(Timed entry, int max, String track) {
        if (entry.span().end > max) throw new IllegalArgumentException(track + " extends past timeline end");
    }

    private static <T extends Timed> T at(List<T> entries, int tick) {
        for (T entry : entries) if (entry.span().contains(tick)) return entry;
        return null;
    }

    private static void image(String asset) { path(asset, List.of(".png")); }

    private static void path(String asset, List<String> extensions) {
        if (asset == null || !asset.matches("[a-zA-Z0-9_-]+(?:/[a-zA-Z0-9_-]+)*\\.[a-z]+")
            || extensions.stream().noneMatch(asset::endsWith)) {
            throw new IllegalArgumentException("Invalid cutscene asset path: " + asset);
        }
    }
}

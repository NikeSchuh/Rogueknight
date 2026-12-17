package io.github.nikeschuh.rogueknight.cinematic;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.List;
import java.util.Objects;

/** The same end state is produced by natural playback, an advance off the last beat, or skip. */
public record CutsceneEndState(ContentId scene, List<ContentId> flags) {
    public CutsceneEndState {
        Objects.requireNonNull(scene);
        flags = List.copyOf(flags);
        if (flags.stream().anyMatch(flag -> !flag.value().contains(":flag/") || flag.equals(receiptFor(scene)))
            || flags.stream().distinct().count() != flags.size()) {
            throw new IllegalArgumentException("Invalid cutscene end flags");
        }
    }

    public ContentId receipt() { return receiptFor(scene); }

    static ContentId receiptFor(ContentId scene) {
        String id = scene.value();
        int separator = id.indexOf(':');
        return new ContentId(id.substring(0, separator) + ":flag/cutscene-finished/" + id.substring(separator + 1));
    }

    /** Game-thread operation. Receipt and flags join the same queued save snapshot. */
    public boolean commitTo(RunProgress progress) {
        if (progress.flag(receipt())) return false;
        for (var flag : flags) progress.setFlag(flag);
        progress.dialogueFlag(receipt(), true); // also queues the autosave after the full outcome
        return true;
    }
}

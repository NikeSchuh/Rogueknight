package io.github.nikeschuh.rogueknight.save;

import java.io.IOException;

/** Read-only slot check for the title menu. Do not silently start over an incompatible save. */
public record SaveNotice(String title, String detail, boolean blocksPlay) {
    public static final SaveNotice UNAVAILABLE_LOCATION = new SaveNotice("Saved location is unavailable",
        "Your save file was not changed.", true);
    public static final SaveNotice EMPTY = new SaveNotice("", "", false);

    public static SaveNotice inspect(SaveStore store) {
        try {
            return store.load().map(SaveNotice::forLoaded).orElse(EMPTY);
        } catch (IOException error) {
            return failure(error);
        }
    }

    static SaveNotice forLoaded(SaveStore.Loaded loaded) {
        if (loaded.originalVersion() < SaveSnapshot.CURRENT_VERSION) {
            return new SaveNotice("Older save verified",
                "Version " + loaded.originalVersion() + " upgraded to " + SaveSnapshot.CURRENT_VERSION
                    + " in memory. The file is unchanged.", false);
        }
        if (loaded.source() == SaveStore.Source.BACKUP) {
            return new SaveNotice("Last-good backup verified", "The primary save was not changed.", false);
        }
        return EMPTY;
    }

    public static SaveNotice failure(IOException failure) {
        if (failure.getCause() instanceof SaveCodec.UnsupportedVersion version) {
            if (version.version() > SaveSnapshot.CURRENT_VERSION) {
                return new SaveNotice("Save is from a newer game version",
                    "Save v" + version.version() + "; this build reads v" + SaveSnapshot.CURRENT_VERSION
                        + ". Update the game. Your save was not changed.", true);
            }
            return new SaveNotice("Save version is not supported",
                "No migration for v" + version.version() + ". Your save was not changed.", true);
        }
        return new SaveNotice("Save could not be read", "Your save files were not changed.", true);
    }
}

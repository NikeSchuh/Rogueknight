package io.github.nikeschuh.rogueknight.save;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Objects;
import java.util.Optional;

/** Single-writer save slot. A temporary file is never a load candidate. */
public final class SaveStore {
    public enum Source { PRIMARY, BACKUP }
    public record Loaded(SaveSnapshot snapshot, Source source, int originalVersion) {
        public Loaded(SaveSnapshot snapshot, Source source) { this(snapshot, source, snapshot.version()); }
    }

    @FunctionalInterface
    interface CommitBoundary {
        void beforePrimaryReplace() throws IOException;
    }

    private record Valid(SaveCodec.Decoded decoded, String json) {
        Loaded loaded(Source source) { return new Loaded(decoded.snapshot(), source, decoded.originalVersion()); }
    }

    public static final class SlotChanged extends IOException {
        SlotChanged() { super("Save slot changed after confirmation opened."); }
    }

    /** Opaque identity of both files shown to the player before a destructive action. */
    public record Revision(Stamp primary, Stamp backup) {
        public boolean occupied() { return primary != null || backup != null; }
    }

    public record Stamp(long size, FileTime modified, Object fileKey) {}

    private final Path primary;
    private final Path backup;
    private final Path directory;

    public SaveStore(Path file) {
        this.primary = Objects.requireNonNull(file, "save file").toAbsolutePath().normalize();
        if (primary.getFileName() == null) throw new IllegalArgumentException("Expected a save filename");
        directory = primary.getParent();
        backup = primary.resolveSibling(primary.getFileName() + ".bak");
    }

    public java.time.Instant modifiedAt(Source source) throws IOException {
        return Files.getLastModifiedTime(source == Source.PRIMARY ? primary : backup, LinkOption.NOFOLLOW_LINKS).toInstant();
    }

    public synchronized Revision revision() throws IOException {
        return new Revision(stamp(primary), stamp(backup));
    }

    private static Stamp stamp(Path path) throws IOException {
        try {
            var a = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!a.isRegularFile()) throw new IOException(path.getFileName() + ": expected a regular file");
            return new Stamp(a.size(), a.lastModifiedTime(), a.fileKey());
        } catch (NoSuchFileException absent) {
            return null;
        }
    }

    private void verifyRevision(Revision expected) throws IOException {
        if (!Objects.requireNonNull(expected, "confirmed slot").occupied() || !revision().equals(expected)) {
            throw new SlotChanged();
        }
    }

    public synchronized void overwrite(SaveSnapshot snapshot, Revision confirmed) throws IOException {
        verifyRevision(confirmed);
        // Keep unknown versions intact; only an explicit Delete may remove an incompatible slot.
        try {
            read(backup);
        } catch (SaveCodec.UnsupportedVersion error) {
            throw new IOException(backup.getFileName() + ": " + error.getMessage(), error);
        } catch (NoSuchFileException | DamagedSnapshot ignored) {
            // There is no newer backup to protect.
        }
        write(snapshot);
    }

    public synchronized void delete(Revision confirmed) throws IOException {
        verifyRevision(confirmed);
        var removed = Files.createTempDirectory(directory, "." + primary.getFileName() + "-deleted-");
        var priorBackup = removed.resolve(backup.getFileName());
        var priorPrimary = removed.resolve(primary.getFileName());
        boolean backupMoved = false;
        boolean committed = false;
        try {
            // Move the backup first, so a failed/interrupted delete keeps a loadable primary.
            if (confirmed.backup() != null) {
                replace(backup, priorBackup);
                backupMoved = true;
            }
            if (confirmed.primary() != null) replace(primary, priorPrimary);
            committed = true;
        } catch (IOException failure) {
            if (backupMoved) {
                try { replace(priorBackup, backup); }
                catch (IOException rollback) { failure.addSuppressed(rollback); }
            }
            throw failure;
        } finally {
            // Never remove staged recovery bytes after a failed rollback.
            if (committed) {
                try {
                    Files.deleteIfExists(priorPrimary);
                    Files.deleteIfExists(priorBackup);
                    Files.deleteIfExists(removed);
                } catch (IOException ignored) {
                    // Slot was removed atomically from its live names; stale staging is not loadable.
                }
            } else {
                try { Files.deleteIfExists(removed); } catch (IOException ignored) { }
            }
        }
    }

    public synchronized void create(SaveSnapshot snapshot) throws IOException {
        if (!Files.notExists(primary, LinkOption.NOFOLLOW_LINKS)
            || !Files.notExists(backup, LinkOption.NOFOLLOW_LINKS)) {
            throw new java.nio.file.FileAlreadyExistsException(primary.getFileName().toString());
        }
        write(snapshot);
    }

    public synchronized void write(SaveSnapshot snapshot) throws IOException {
        write(snapshot, () -> {});
    }

    synchronized void write(SaveSnapshot snapshot, CommitBoundary boundary) throws IOException {
        byte[] next = SaveCodec.encode(Objects.requireNonNull(snapshot, "snapshot")).getBytes(StandardCharsets.UTF_8);
        Files.createDirectories(directory);
        requireRegularOrAbsent(backup);
        var previous = readPriorPrimary();
        var staged = Files.createTempFile(directory, primary.getFileName() + ".", ".pending");
        try {
            forceWrite(staged, next);
            if (previous != null) replaceBackup(previous.json().getBytes(StandardCharsets.UTF_8));
            boundary.beforePrimaryReplace();
            replace(staged, primary);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    /** If the primary is corrupt or missing, return the last valid backup without rewriting disk. */
    public synchronized Optional<Loaded> load() throws IOException {
        IOException mainFailure;
        boolean mainMissing = false;
        try {
            return Optional.of(read(primary).loaded(Source.PRIMARY));
        } catch (SaveCodec.UnsupportedVersion error) {
            throw new IOException(primary.getFileName() + ": " + error.getMessage(), error);
        } catch (NoSuchFileException error) {
            mainMissing = true;
            mainFailure = error;
        } catch (IOException error) {
            mainFailure = error;
        }
        try {
            return Optional.of(read(backup).loaded(Source.BACKUP));
        } catch (NoSuchFileException error) {
            if (mainMissing) return Optional.empty();
            mainFailure.addSuppressed(error);
            throw mainFailure;
        } catch (SaveCodec.UnsupportedVersion error) {
            throw new IOException(backup.getFileName() + ": " + error.getMessage(), error);
        } catch (IOException error) {
            mainFailure.addSuppressed(error);
            throw mainFailure;
        }
    }

    private Valid readPriorPrimary() throws IOException {
        try {
            return read(primary);
        } catch (NoSuchFileException | DamagedSnapshot error) {
            // A missing/torn primary must not replace the last known-good backup.
            return null;
        } catch (SaveCodec.UnsupportedVersion error) {
            throw new IOException(primary.getFileName() + ": " + error.getMessage(), error);
        }
    }

    private Valid read(Path path) throws IOException {
        requireRegularOrAbsent(path);
        String json;
        try {
            json = Files.readString(path, StandardCharsets.UTF_8);
        } catch (java.nio.charset.CharacterCodingException error) {
            throw new DamagedSnapshot(path, error);
        }
        try {
            return new Valid(SaveCodec.decodeWithVersion(json), json);
        } catch (SaveCodec.UnsupportedVersion error) {
            throw error;
        } catch (IllegalArgumentException error) {
            throw new DamagedSnapshot(path, error);
        }
    }

    private void replaceBackup(byte[] lastGood) throws IOException {
        var staged = Files.createTempFile(directory, backup.getFileName() + ".", ".pending");
        try {
            forceWrite(staged, lastGood);
            replace(staged, backup);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static void requireRegularOrAbsent(Path path) throws IOException {
        try {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()) throw new IOException(path.getFileName() + ": expected a regular file");
        } catch (NoSuchFileException missing) {
            // Managed slots need not exist before the first save.
        }
    }

    private static void forceWrite(Path staged, byte[] bytes) throws IOException {
        try (var file = FileChannel.open(staged, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            var data = ByteBuffer.wrap(bytes);
            while (data.hasRemaining()) file.write(data);
            file.force(true);
        }
    }

    private void replace(Path staged, Path destination) throws IOException {
        // Do not fall back to a non-atomic replacement: leaving the prior save is safer.
        Files.move(staged, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        forceDirectory(destination.getParent());
        if (!staged.getParent().equals(destination.getParent())) forceDirectory(staged.getParent());
    }

    private static void forceDirectory(Path folder) {
        try (var parent = FileChannel.open(folder, StandardOpenOption.READ)) {
            parent.force(true);
        } catch (IOException | UnsupportedOperationException unsupported) {
            // Directory sync is best effort on providers such as Windows. The file itself was forced.
        }
    }

    private static final class DamagedSnapshot extends IOException {
        DamagedSnapshot(Path path, Exception cause) {
            super(path.getFileName() + ": unreadable save snapshot", cause);
        }
    }
}

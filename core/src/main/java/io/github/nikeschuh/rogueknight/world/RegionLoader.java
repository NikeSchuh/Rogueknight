package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.Objects;
import java.util.Optional;

/** Acquires and validates a candidate in isolation, then releases the departed region. */
public final class RegionLoader<T> implements AutoCloseable {
    public interface Lease<T> extends AutoCloseable {
        T value();
        @Override void close();
    }

    @FunctionalInterface
    public interface Acquire<T> {
        /** A failed acquisition must release any partial assets it acquired. */
        Lease<T> load(RegionCatalog.Region profile);
    }

    private final RegionCatalog catalog;
    private final Acquire<T> acquire;
    private Lease<T> active;
    private RegionCatalog.Region profile;
    private boolean closed;

    public RegionLoader(RegionCatalog catalog, Acquire<T> acquire) {
        this.catalog = Objects.requireNonNull(catalog);
        this.acquire = Objects.requireNonNull(acquire);
    }

    public T enter(ContentId id) {
        if (closed) throw new IllegalStateException("Region loader is closed");
        var next = catalog.require(id);
        if (next.equals(profile)) return active.value();
        var candidate = Objects.requireNonNull(acquire.load(next), "asset lease");
        final T value;
        try { value = Objects.requireNonNull(candidate.value(), "loaded region"); }
        catch (RuntimeException | Error failure) {
            try { candidate.close(); }
            catch (RuntimeException | Error cleanup) { if (cleanup != failure) failure.addSuppressed(cleanup); }
            throw failure;
        }
        var previous = active;
        active = candidate;
        profile = next;
        if (previous != null) previous.close();
        return value;
    }

    public Optional<RegionCatalog.Region> profile() { return Optional.ofNullable(profile); }

    /** Leaves the current region without closing the loader. Safe to call twice. */
    public void exit() {
        var previous = active;
        active = null;
        profile = null;
        if (previous != null) previous.close();
    }

    @Override public void close() {
        if (!closed) {
            closed = true;
            exit();
        }
    }
}

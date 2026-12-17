package io.github.nikeschuh.rogueknight.content;

import java.util.Objects;
import java.util.regex.Pattern;

/** Stable reference in namespace:path form. */
public record ContentId(String value) {
    private static final Pattern FORMAT = Pattern.compile("[a-z][a-z0-9_-]*:[a-z0-9_-]+(?:/[a-z0-9_-]+)*");

    public ContentId {
        Objects.requireNonNull(value, "Content ID");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid namespaced ID '" + value + "'; expected namespace:path");
        }
    }

    @Override public String toString() {
        return value;
    }
}

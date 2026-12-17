package io.github.nikeschuh.rogueknight.access;

/** Reveals dialogue without splitting Unicode code points; zero speed means instant. */
public final class TextReveal {
    private TextReveal() {}

    public static String at(String line, double elapsed, int perSecond) {
        int total = line.codePointCount(0, line.length());
        int count = perSecond == 0 ? total : (int) Math.min(total, Math.max(0, elapsed) * perSecond);
        return line.substring(0, line.offsetByCodePoints(0, count));
    }
}

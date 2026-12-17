package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.MapProperties;

/** Optional biome atmosphere authored on each room; colors are unlit RGB in the composite. */
public record FogProfile(int rgb, float density) {
    public static final FogProfile CLEAR = new FogProfile(0, 0);
    public static final float MAX_DENSITY = .60f;

    public FogProfile {
        if (rgb < 0 || rgb > 0xffffff || !(density >= 0f && density <= MAX_DENSITY)) {
            throw new IllegalArgumentException("Expected a fog tint and density between 0 and " + MAX_DENSITY);
        }
    }

    public float red() { return (rgb >> 16 & 0xff) / 255f; }
    public float green() { return (rgb >> 8 & 0xff) / 255f; }
    public float blue() { return (rgb & 0xff) / 255f; }

    static FogProfile read(String file, MapProperties props) {
        Object tint = props.get("fogTint"), density = props.get("fogDensity");
        if (tint == null && density == null) return CLEAR;
        if (!(tint instanceof String hex) || !hex.matches("[0-9a-fA-F]{6}")
                || !(density instanceof Float amount) || !(amount >= 0f && amount <= MAX_DENSITY)) {
            throw new IllegalArgumentException(file + ": fogTint must be six-digit RGB and fogDensity a Tiled float from 0 to "
                + MAX_DENSITY);
        }
        return new FogProfile(Integer.parseInt(hex, 16), amount);
    }
}

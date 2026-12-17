package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;

/** Footstep material is authored on the ground tile, not inferred from input or wall art. */
public enum FootstepSurface {
    WOOD("wood", 104), STONE("stone", 82);

    private final String file;
    private final int millis;
    FootstepSurface(String material, int millis) {
        this.file = "audio/footsteps/" + material + ".wav";
        this.millis = millis;
    }

    public String file() { return file; }
    public int durationTicks() { return (millis * 60 + 999) / 1000; }

    static FootstepSurface at(TiledMapTileLayer floor, double x, double y) {
        var cell = floor.getCell((int) Math.floor(x / floor.getTileWidth()),
            (int) Math.floor(y / floor.getTileHeight()));
        var tile = cell == null ? null : cell.getTile();
        if (tile == null) return null;
        return "wood".equals(tile.getProperties().get("surface")) ? WOOD : STONE;
    }
}

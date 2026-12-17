package io.github.nikeschuh.rogueknight.world;

import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.tiles.StaticTiledMapTile;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class FootstepSurfaceTest {
    @Test
    void tileMaterialIsReadFromResolvedFootCoordinates() {
        var floor = new TiledMapTileLayer(3, 1, 16, 16);
        var wood = new StaticTiledMapTile(new TextureRegion());
        wood.getProperties().put("surface", "wood");
        floor.setCell(0, 0, new TiledMapTileLayer.Cell().setTile(wood));
        var stone = new StaticTiledMapTile(new TextureRegion());
        floor.setCell(1, 0, new TiledMapTileLayer.Cell().setTile(stone));
        assertEquals(FootstepSurface.WOOD, FootstepSurface.at(floor, 15.9, 8));
        assertEquals(FootstepSurface.STONE, FootstepSurface.at(floor, 16, 8));
        assertNull(FootstepSurface.at(floor, 40, 8));
        assertNull(FootstepSurface.at(floor, -1, 8));
    }
}

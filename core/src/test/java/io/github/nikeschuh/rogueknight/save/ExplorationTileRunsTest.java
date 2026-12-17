package io.github.nikeschuh.rogueknight.save;

import com.badlogic.gdx.utils.JsonReader;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Tile;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class ExplorationTileRunsTest {
    @Test
    void parsesLegacyPairsAndConsecutiveRuns() {
        assertEquals(Set.of(new Tile(1, 2), new Tile(5, 6), new Tile(6, 6), new Tile(7, 6)),
            read("[[1,2],[5,6,3]]", 10));
        assertEquals(Set.of(new Tile(Integer.MAX_VALUE, 0)), read("[[2147483647,0]]", 1));
        assertEquals(Set.of(), read("[]", 0));
    }

    @Test
    void rejectsOverlapOverflowOversizedExpansionAndInvalidWidths() {
        for (String json : new String[] {"[[1,2,2],[2,2]]", "[[2147483647,0,2]]", "[[0,0,0]]", "[[0,0,-1]]",
            "[[0,0,999999999]]", "[[1,2,4,8]]", "[[0,0,0.5]]", "[[-1,0]]", "{}", "[0]"} ) {
            var error = assertThrows(IllegalArgumentException.class, () -> read(json, Integer.MAX_VALUE), json);
            assertTrue(error.getMessage().startsWith("exploration.test"));
        }
        assertThrows(IllegalArgumentException.class, () -> read("[[0,0,3],[0,1,2]]", 4));
    }

    private static Set<Tile> read(String json, int budget) {
        return ExplorationTileRuns.read(new JsonReader().parse(json), "exploration.test", budget);
    }
}

package io.github.nikeschuh.rogueknight.save;

import com.badlogic.gdx.utils.JsonReader;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes;
import io.github.nikeschuh.rogueknight.content.ContentId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class SaveMigrationTest {
    @TempDir Path temp;

    @Test
    void legacyFixturePreservesProgressAndAddsOnlyMissingFieldsWithoutWriting() throws IOException {
        var slot = temp.resolve("slot.json");
        var fixture = fixture();
        Files.writeString(slot, fixture);
        var store = new SaveStore(slot);
        var loaded = store.load().orElseThrow();
        var result = loaded.snapshot();
        assertEquals(0, loaded.originalVersion());
        assertEquals(SaveSnapshot.CURRENT_VERSION, result.version());
        assertEquals(9007199254740993L, result.seed());
        assertEquals(id("shrine/lantern-shrine"), result.shrine().shrineId());
        assertEquals(92, result.player().health());
        assertEquals(192.25, result.player().x());
        assertEquals(CombatAttributes.ROWAN_BASE, result.player().baseAttributes());
        assertEquals(3, result.player().flaskCharges());
        assertEquals(id("item/starter-sword"), result.equipment().get(id("slot/weapon")));
        assertEquals(Map.of(id("flag/watch-cleared"), true), result.worldFlags());
        assertEquals(Set.of(id("fact/bellguard-windup")), result.discoveredFacts());
        assertEquals(Map.of(id("room/ashwick-entry"), Set.of(), id("room/ashwick-courtyard"), Set.of()), result.exploration());
        assertEquals(fixture, Files.readString(slot));
        assertEquals(result, SaveCodec.decode(SaveCodec.encode(result)));
        assertFalse(SaveNotice.inspect(store).blocksPlay());
    }

    @Test
    void futureSlotNeverFallsBackOrWritesAndShowsActionableNotice() throws IOException {
        var slot = temp.resolve("slot.json");
        var backup = temp.resolve("slot.json.bak");
        byte[] newer = "{\"version\":99,\"customData\":\"keep me\"}\n".getBytes(StandardCharsets.UTF_8);
        Files.write(slot, newer);
        Files.writeString(backup, fixture());
        var store = new SaveStore(slot);
        var result = SaveNotice.inspect(store);
        assertTrue(result.blocksPlay());
        assertEquals("Save is from a newer game version", result.title());
        assertTrue(result.detail().contains("Save v99; this build reads v" + SaveSnapshot.CURRENT_VERSION + ""));
        assertTrue(result.detail().contains("Update the game"));
        assertTrue(result.detail().contains("Your save was not changed"));
        assertArrayEquals(newer, Files.readAllBytes(slot));
        assertEquals(fixture(), Files.readString(backup));
    }

    @Test
    void registryCannotSkipVersionsAndUnknownVersionsDoNotRunMigrations() {
        var root = new JsonReader().parse("{\"version\":0}");
        var broken = new SaveMigrations(Map.of(0, value -> {
            value.get("version").set(2L, null);
            return value;
        }));
        assertThrows(IllegalStateException.class, () -> broken.upgrade(root, 0));
        assertThrows(SaveCodec.UnsupportedVersion.class, () -> broken.upgrade(root, 99));
        assertThrows(SaveCodec.UnsupportedVersion.class, () -> new SaveMigrations(Map.of()).upgrade(root, 0));
    }

    private String fixture() throws IOException {
        try (var in = getClass().getResourceAsStream("/saves/prototype-v0.json")) {
            assertNotNull(in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static ContentId id(String tail) { return new ContentId("rogueknight:" + tail); }
}

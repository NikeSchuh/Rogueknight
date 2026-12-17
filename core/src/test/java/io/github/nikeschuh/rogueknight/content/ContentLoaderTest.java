package io.github.nikeschuh.rogueknight.content;

import io.github.nikeschuh.rogueknight.content.ContentLoader.Source;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ContentLoaderTest {
    private static final String BELLGUARD = """
        [{"type":"enemy","id":"rogueknight:enemy/bellguard","name":"Bellguard","maxHealth":8}]
        """;

    @Test
    void loadsBundledTypesByIdAndResolvesForwardReferencesAcrossFiles() {
        var content = ContentLoader.loadBundled();
        var encounter = content.encounter(new ContentId("rogueknight:encounter/ashwick-watch")).orElseThrow();
        assertEquals("Ashwick Watch", encounter.name());
        assertEquals(2, encounter.enemies().size());
        var enemy = content.enemy(encounter.enemies().get(0)).orElseThrow();
        assertEquals("Bellguard", enemy.name());
        assertEquals(8, enemy.maxHealth());
    }

    @Test
    void duplicateReportsBothFilesAndRecordNames() {
        var exception = assertThrows(IllegalArgumentException.class, () -> ContentLoader.load(List.of(
            new Source("enemies.json", BELLGUARD),
            new Source("copy.json", BELLGUARD.replace("Bellguard", "Bellguard Copy")))));
        assertDiagnostic(exception, "copy.json", "Bellguard Copy", "duplicate ID", "enemies.json", "record 'Bellguard'");
    }

    @Test
    void unresolvedReferenceReportsSourceRecordFieldAndTarget() {
        var exception = assertThrows(IllegalArgumentException.class, () -> ContentLoader.load(List.of(
            new Source("encounters.json", """
            [{"type":"encounter","id":"dev:watch","name":"Broken Watch","enemies":["dev:ghost"]}]
            """),
            new Source("enemies.json", BELLGUARD))));
        assertDiagnostic(exception, "encounters.json", "Broken Watch", "enemies[0]", "unresolved", "dev:ghost");
    }

    @Test
    void rejectsWrongReferenceTypeAndInvalidIds() {
        var wrongType = assertThrows(IllegalArgumentException.class, () -> ContentLoader.load(List.of(
            new Source("encounters.json", """
            [{"type":"encounter","id":"dev:watch","name":"Recursive Watch","enemies":["dev:watch"]}]
            """))));
        assertDiagnostic(wrongType, "encounters.json", "Recursive Watch", "expected an enemy");
        var badId = assertThrows(IllegalArgumentException.class, () -> ContentLoader.load(List.of(
            new Source("enemies.json", BELLGUARD.replace("rogueknight:enemy/bellguard", "bellguard")))));
        assertDiagnostic(badId, "enemies.json", "Bellguard", "Invalid namespaced ID");
    }

    private static void assertDiagnostic(Exception exception, String... fragments) {
        for (var fragment : fragments) {
            assertTrue(exception.getMessage().contains(fragment), exception::getMessage);
        }
    }
}

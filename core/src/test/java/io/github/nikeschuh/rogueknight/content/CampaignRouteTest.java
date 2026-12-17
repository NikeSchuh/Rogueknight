package io.github.nikeschuh.rogueknight.content;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CampaignRouteTest {
    @Test
    void followsAllTenRegionsInOrderFromAshwickWithOneUniqueReservationOfEachKind() {
        var route = CampaignRoute.loadDefault();
        var expected = List.of("Briarwatch", "Drowned Fen", "Emberworks", "Hollowwood", "Rimecauseway",
            "Sunken Choir", "Brass Meridian", "Carrion Heights", "Glassmere", "Black Reliquary");
        assertEquals(new ContentId("rogueknight:region/ashwick"), route.startsAfter());
        assertEquals(expected, route.regions().stream().map(CampaignRoute.Region::name).toList());
        var reached = new ArrayList<String>();
        var allocated = new HashSet<ContentId>();
        var cursor = route.startsAfter();
        for (int i = 0; i < expected.size(); i++) {
            var next = route.nextRegion(cursor).orElseThrow();
            reached.add(next.name());
            assertEquals(next, route.region(next.id()).orElseThrow());
            assertTrue(allocated.add(next.id()));
            assertTrue(allocated.add(next.dungeon()));
            assertTrue(allocated.add(next.shrine()));
            assertTrue(allocated.add(next.boss()));
            cursor = next.id();
        }
        assertEquals(expected, reached);
        assertEquals(40, allocated.size());
        assertTrue(route.nextRegion(cursor).isEmpty());
    }

    @Test
    void verifiesBoundaryWithExistingPlayableManifestInReleaseAndDevelopment() throws IOException {
        var manifest = resource("content/campaign.json");
        var route = CampaignRoute.loadDefault();
        route.verifyPlayablePredecessor("campaign.json", manifest);
        for (var mode : CampaignManifestValidator.Mode.values()) {
            assertEquals(List.of(), CampaignManifestValidator.validate("campaign.json", manifest, mode));
        }
        assertThrows(IllegalArgumentException.class, () -> route.verifyPlayablePredecessor("substitute.json",
            manifest.replace("rogueknight:region/ashwick", "rogueknight:region/elsewhere")));
        assertThrows(IllegalArgumentException.class, () -> route.verifyPlayablePredecessor("stub.json",
            "{\"regions\":[{\"id\":\"rogueknight:region/ashwick\",\"placeholder\":true}]}"));
        assertThrows(IllegalArgumentException.class, () -> route.verifyPlayablePredecessor("roomless.json",
            """
            {"regions":[{"id":"rogueknight:region/ashwick","rooms":["rogueknight:room/stub"]}],
             "rooms":[{"id":"rogueknight:room/stub","region":"rogueknight:region/ashwick","placeholder":true}],"actors":[]}
            """));
    }

    @Test
    void rejectsShortcutCycleAndMissingExplicitTerminalLink() throws IOException {
        var route = resource(CampaignRoute.RESOURCE);
        invalid(route.replace("\"next\": \"rogueknight:region/drowned-fen\"",
            "\"next\": \"rogueknight:region/emberworks\""), ".next: expected rogueknight:region/drowned-fen");
        invalid(route.replace("\"next\": null", "\"next\": \"rogueknight:region/briarwatch\""),
            ".next: expected null at the final stop");
        invalid(route.replace("\"next\": null", "\"nex\": null"), ".next: expected an explicit");
    }

    @Test
    void rejectsWrongKindDuplicateAndMissingReservation() throws IOException {
        var route = resource(CampaignRoute.RESOURCE);
        invalid(route.replace("rogueknight:boss/hollowwood", "rogueknight:actor/hollowwood"), ".boss: expected a boss/ ID");
        invalid(route.replace("rogueknight:shrine/hollowwood", "rogueknight:shrine/emberworks"), ".shrine: duplicate ID");
        invalid(route.replace("\"dungeon\": \"rogueknight:dungeon/hollowwood\"", "\"den\": \"rogueknight:dungeon/hollowwood\""),
            ".dungeon: expected a namespaced dungeon ID");
    }

    private static void invalid(String json, String expected) {
        var failure = assertThrows(IllegalArgumentException.class, () -> CampaignRoute.load("bad-route.json", json));
        assertTrue(failure.getMessage().contains(expected), failure.getMessage());
        assertTrue(failure.getMessage().contains("bad-route.json"), failure.getMessage());
    }

    private static String resource(String name) throws IOException {
        try (var input = CampaignRouteTest.class.getResourceAsStream("/" + name)) {
            assertNotNull(input, name);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

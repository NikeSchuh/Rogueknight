package io.github.nikeschuh.rogueknight.content;

import org.junit.jupiter.api.Test;

import static io.github.nikeschuh.rogueknight.content.CampaignManifestValidator.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

final class CampaignManifestValidatorTest {
    private static final String COMPLETE = """
        {"regions":[{"id":"dev:region","rooms":["dev:room"]}],
         "rooms":[{"id":"dev:room","region":"dev:region","actors":["dev:actor"]}],
         "actors":[{"id":"dev:actor"}]}
        """;

    @Test
    void validDependencyGraphPassesRelease() {
        assertTrue(CampaignManifestValidator.validate("campaign.json", COMPLETE, RELEASE).isEmpty());
    }

    @Test
    void markedIncompleteRoomPassesDevelopmentButAllPlaceholdersFailRelease() {
        var stub = COMPLETE.replace("\"region\":\"dev:region\",\"actors\":[\"dev:actor\"]", "\"placeholder\":true")
            .replace("\"actors\":[{\"id\":\"dev:actor\"}]", "\"actors\":[{\"id\":\"dev:actor\",\"placeholder\":true}]");
        assertTrue(CampaignManifestValidator.validate("campaign.json", stub, DEVELOPMENT).isEmpty());
        var errors = CampaignManifestValidator.validate("campaign.json", stub, RELEASE);
        assertEquals(2L, errors.stream().filter(x -> x.contains("placeholder is not allowed in release")).count(), errors::toString);
        assertTrue(errors.stream().anyMatch(x -> x.contains("dev:room")), errors::toString);
        assertTrue(errors.stream().anyMatch(x -> x.contains("dev:actor")), errors::toString);
    }

    @Test
    void developmentRejectsMissingWrongTypeAndUnmarkedRecords() {
        var broken = COMPLETE.replace("\"actors\":[\"dev:actor\"]", "\"actors\":[\"dev:missing\",\"dev:region\"]");
        var errors = CampaignManifestValidator.validate("campaign.json", broken, DEVELOPMENT);
        assertTrue(errors.stream().anyMatch(x -> x.contains("campaign.json rooms[0] (dev:room).actors: unresolved actor ID dev:missing")), errors::toString);
        assertTrue(errors.stream().anyMatch(x -> x.contains("dev:region has the wrong type")), errors::toString);
        var unmarked = COMPLETE.replace(",\"region\":\"dev:region\"", "");
        assertFalse(CampaignManifestValidator.validate("campaign.json", unmarked, DEVELOPMENT).isEmpty());
    }

    @Test
    void rejectsDuplicateIdsAndRoomsNotListedByTheirOwner() {
        var broken = COMPLETE.replace("\"rooms\":[\"dev:room\"]", "\"rooms\":[]")
            .replace("{\"id\":\"dev:actor\"}", "{\"id\":\"dev:actor\"},{\"id\":\"dev:actor\"}");
        var errors = CampaignManifestValidator.validate("campaign.json", broken, DEVELOPMENT);
        assertTrue(errors.stream().anyMatch(x -> x.contains("duplicate ID")), errors::toString);
        assertTrue(errors.stream().anyMatch(x -> x.contains("does not list this room")), errors::toString);
    }
}

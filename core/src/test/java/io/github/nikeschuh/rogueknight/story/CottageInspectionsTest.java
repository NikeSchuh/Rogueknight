package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.animation.ActorFacing;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.dialogue.DialogueConversation;
import io.github.nikeschuh.rogueknight.dialogue.DialoguePreview;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveCodec;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.world.FootCollision;
import io.github.nikeschuh.rogueknight.world.InteractionTargeting;
import io.github.nikeschuh.rogueknight.world.RoomMap;
import io.github.nikeschuh.rogueknight.world.RoomTravel;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CottageInspectionsTest {
    private static ContentId node(String name) { return new ContentId("rogueknight:dialogue/cottage/" + name); }

    @Test void inspectionIsReadOnlyAndDepartureNeedsAConfirmedReply() {
        var catalog = ContentLoader.loadBundled();
        var original = SaveSlots.newRun(73, RoomTravel.COTTAGE, 120, 60);
        var run = new RunProgress(original);
        for (String id : List.of("hearth", "wedding-ribbon")) {
            for (int repeat = 0; repeat < 2; repeat++) {
                var scene = new DialogueConversation(catalog, node(id), run);
                assertEquals(List.of("End conversation"), scene.page().replies());
                assertFalse(scene.confirm(0));
            }
        }
        assertFalse(run.autosave().pending(), "Reading household details cannot write progress");
        assertTrue(run.worldFlags().isEmpty());

        var conversation = new DialogueConversation(catalog, MorningRoutine.WAKE, run);
        for (int line = 0; line < 13; line++) assertTrue(conversation.confirm(0));
        assertFalse(conversation.confirm(0), "Finish both conversations before approaching the door");
        var door = new DialogueConversation(catalog, MorningRoutine.entry(node("door"), run), run);
        assertEquals(List.of("Leave for Ashwick"), door.page().replies());
        assertFalse(CottageInspections.departureConfirmed(RoomTravel.COTTAGE, run), "Opening or canceling isn't departure");
        assertFalse(door.confirm(0));
        assertEquals(CottageInspections.LEAVE, run.outcomes().selected(CottageInspections.DEPARTURE).orElseThrow());
        assertTrue(run.autosave().pending());

        var entering = CottageInspections.entryPlayer(original.player(), new RoomMap.Spawn(224, 64));
        var stored = run.snapshotAtShrine(entering, 420, CottageInspections.ASHWICK_CHECKPOINT);
        var loaded = SaveCodec.decode(SaveCodec.encode(stored));
        assertEquals(RoomTravel.ENTRY, loaded.player().roomId());
        assertEquals(224, loaded.player().x());
        assertEquals(64, loaded.player().y());
        assertEquals(ActorFacing.SOUTH, loaded.player().facing());
        assertEquals(original.player().health(), loaded.player().health());
        assertEquals(RoomTravel.ENTRY, loaded.shrine().roomId());
        var restored = new RunProgress(loaded);
        assertTrue(CottageInspections.departureConfirmed(RoomTravel.COTTAGE, restored));
        assertFalse(CottageInspections.departureConfirmed(RoomTravel.ENTRY, restored), "Never leave twice after reload");
    }

    @Test void everyAuthoredInspectionIsReachableAndFitsThePanel() throws Exception {
        var xml = DocumentBuilderFactory.newInstance();
        xml.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        try (var source = getClass().getResourceAsStream("/maps/cottage.tmx")) {
            assertNotNull(source);
            var document = xml.newDocumentBuilder().parse(source);
            var groups = document.getElementsByTagName("objectgroup");
            var boxes = new ArrayList<RoomMap.Box>();
            var targets = new ArrayList<InteractionTargeting.Target>();
            for (int group = 0; group < groups.getLength(); group++) {
                var layer = (Element) groups.item(group);
                var objects = layer.getElementsByTagName("object");
                for (int i = 0; i < objects.getLength(); i++) {
                    var object = (Element) objects.item(i);
                    var box = worldBox(object);
                    if (layer.getAttribute("name").equals("collision")) boxes.add(box);
                    if (layer.getAttribute("name").equals("interactables")) {
                        targets.add(new InteractionTargeting.Target(object.getAttribute("name"), "", box));
                        assertNotNull(ContentLoader.loadBundled().dialogueNode(new ContentId(property(object, "dialogueNode"))).orElse(null));
                    }
                }
            }
            var collision = new FootCollision(320, 192, boxes);
            verifyReachable(collision, targets, "cottage-hearth-inspection", 44, 32);
            verifyReachable(collision, targets, "cottage-wedding-ribbon", 194, 44);
            verifyReachable(collision, targets, "cottage-door-inspection", 280, 26);
        }
        for (String id : List.of("hearth", "wedding-ribbon", "door", "door-before-bedside", "door-before-kit")) {
            var report = new ByteArrayOutputStream();
            try (var out = new PrintStream(report, true, StandardCharsets.UTF_8)) {
                assertEquals(0, DialoguePreview.run(new String[] { "--start=" + node(id).value() }, out));
                assertTrue(report.toString(StandardCharsets.UTF_8).contains("0 overflow warning(s)"));
            }
        }
    }

    private static RoomMap.Box worldBox(Element object) {
        float height = Float.parseFloat(object.getAttribute("height"));
        return new RoomMap.Box(Float.parseFloat(object.getAttribute("x")),
            192 - height - Float.parseFloat(object.getAttribute("y")), Float.parseFloat(object.getAttribute("width")), height);
    }

    private static String property(Element object, String key) {
        var properties = object.getElementsByTagName("property");
        for (int p = 0; p < properties.getLength(); p++) {
            var property = (Element) properties.item(p);
            if (key.equals(property.getAttribute("name"))) return property.getAttribute("value");
        }
        throw new AssertionError("Missing property " + key + " on " + object.getAttribute("name"));
    }

    private static void verifyReachable(FootCollision collision, List<InteractionTargeting.Target> targets,
                                        String requested, int x, int y) {
        assertTrue(collision.canStand(x, y), requested);
        var target = targets.stream().filter(t -> t.id().equals(requested)).findFirst().orElseThrow();
        var selected = InteractionTargeting.select(targets, x, y, target.centerX() - x, target.centerY() - y);
        assertEquals(target, selected.orElseThrow());
    }
}

package io.github.nikeschuh.rogueknight.cinematic;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CottageContinuityTest {
    private static InputStreamReader text(String path) {
        return new InputStreamReader(CottageContinuityTest.class.getResourceAsStream(path), StandardCharsets.UTF_8);
    }

    private static BufferedImage image(String path) throws Exception {
        try (var source = CottageContinuityTest.class.getResourceAsStream(path)) {
            assertNotNull(source, path);
            return ImageIO.read(source);
        }
    }

    @Test void wakeEndsOnSameIdlePixelsAndBedsideFootAnchor() throws Exception {
        CutsceneTimeline timeline;
        try (var reader = text("/cinematics/nightmare.json")) {
            timeline = CutsceneLoader.read(reader, "nightmare");
        }
        var wake = timeline.view(546).sprites().get(0);
        assertEquals(0, wake.frameAt(546).column());
        assertEquals(4, wake.frameAt(585).column());
        assertEquals(5, wake.frameAt(586).column());
        assertEquals(5, wake.frameAt(659).column());
        var idle = image("/sprites/actors/rowan-idle.png");
        var sheet = image("/" + wake.asset());
        for (int facing = 0; facing < 3; facing++) {
            for (int i = 0; i < 32; i++) for (int j = 0; j < 32; j++) {
                assertEquals(idle.getRGB(i, facing * 32 + j),
                    sheet.getRGB(5 * 64 + wake.pivotX() - 16 + i, facing * 64 + wake.pivotY() - 28 + j));
            }
        }
        try (var source = getClass().getResourceAsStream("/maps/cottage.tmx")) {
            var builder = DocumentBuilderFactory.newInstance();
            builder.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var map = builder.newDocumentBuilder().parse(source).getDocumentElement();
            var objects = map.getElementsByTagName("object");
            boolean found = false;
            for (int i = 0; i < objects.getLength(); i++) {
                var spawn = (org.w3c.dom.Element) objects.item(i);
                if (!"player".equals(spawn.getAttribute("name"))) continue;
                int x = Integer.parseInt(spawn.getAttribute("x")) + Integer.parseInt(spawn.getAttribute("width")) / 2;
                int y = Integer.parseInt(spawn.getAttribute("y")) + Integer.parseInt(spawn.getAttribute("height")) / 2;
                assertEquals(wake.x(), x);
                assertEquals(CutsceneTimeline.HEIGHT - wake.y(), y);
                found = true;
            }
            assertTrue(found, "No bedside player spawn");
        }
    }

    @Test void threadBeatReplacesActorPosesAndEndsCleanlyAtTheBell() throws Exception {
        CutsceneTimeline timeline;
        try (var reader = text("/cinematics/nightmare.json")) {
            timeline = CutsceneLoader.read(reader, "nightmare");
        }
        assertEquals(3, timeline.view(371).sprites().size());
        var clips = timeline.view(372).sprites();
        assertEquals(2, clips.size(), "Only the shadow and composite thread strip may draw");
        var thread = clips.get(1);
        assertTrue(thread.asset().endsWith("thread-tear.png"));
        assertEquals(12, thread.frames().size());
        assertEquals(102, thread.frames().stream().mapToInt(CutsceneTimeline.Frame::durationTicks).sum());
        assertEquals(4, thread.frameAt(413).column());
        assertEquals(5, thread.frameAt(414).column());
        assertEquals(11, thread.frameAt(473).column());
        assertEquals(List.of(), timeline.view(474).sprites());
    }
}

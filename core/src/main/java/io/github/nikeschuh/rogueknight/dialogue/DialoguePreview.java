package io.github.nikeschuh.rogueknight.dialogue;

import com.badlogic.gdx.Files.FileType;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Align;
import io.github.nikeschuh.rogueknight.access.AccessOptions;
import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.content.ContentLoader;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.save.SaveSlots;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot;
import io.github.nikeschuh.rogueknight.ui.DialoguePanel;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Headless authoring command. Uses the real dialogue transitions and BMFont layout, never a save file. */
public final class DialoguePreview {
    private static final ContentId DEFAULT_START = new ContentId("rogueknight:dialogue/hearth-thread/ask");
    private static final int MAX_STATES = 10_000;

    private record Visit(ContentId node, SaveSnapshot seed) {}
    private record Seen(ContentId node, Map<ContentId, Boolean> flags, Set<ContentId> facts) {}

    private DialoguePreview() {}

    public static void main(String[] args) {
        int status;
        try {
            status = run(args, System.out);
        } catch (IllegalArgumentException | IOException error) {
            System.err.println("Dialogue preview: " + error.getMessage());
            status = 2;
        }
        if (status != 0) System.exit(status);
    }

    public static int run(String[] args, PrintStream out) throws IOException {
        var files = new ArrayList<ContentLoader.Source>();
        var flags = new LinkedHashMap<ContentId, Boolean>();
        var facts = new HashSet<ContentId>();
        var defaultSave = SaveSlots.newRun(0, RoomTravel.ENTRY, 224, 64);
        var equipment = new LinkedHashMap<>(defaultSave.equipment());
        ContentId start = DEFAULT_START;
        for (String arg : args) {
            int split = arg.indexOf('=');
            if (split < 0) throw new IllegalArgumentException("Expected --option=value: " + arg);
            String key = arg.substring(0, split), value = arg.substring(split + 1);
            switch (key) {
                case "--start" -> start = new ContentId(value);
                case "--flag" -> flags.put(new ContentId(value), true);
                case "--outcome" -> {
                    var id = new ContentId(value);
                    var root = ChoiceOutcomes.parent(id).orElseThrow(() -> new IllegalArgumentException("Not a choice outcome: " + id));
                    if (flags.keySet().stream().anyMatch(existing -> !existing.equals(id)
                            && ChoiceOutcomes.parent(existing).filter(root::equals).isPresent())) {
                        throw new IllegalArgumentException("Conflicting seeded outcomes for " + root);
                    }
                    flags.put(root, true);
                    flags.put(id, true);
                }
                case "--fact" -> facts.add(new ContentId(value));
                case "--no-equip" -> equipment.remove(new ContentId(value));
                case "--equip" -> {
                    int eq = value.indexOf('=');
                    if (eq < 0) throw new IllegalArgumentException("Expected --equip=slot-id=item-id");
                    equipment.put(new ContentId(value.substring(0, eq)), new ContentId(value.substring(eq + 1)));
                }
                case "--file" -> {
                    var file = Path.of(value);
                    files.add(new ContentLoader.Source(file.toString(), Files.readString(file)));
                }
                default -> throw new IllegalArgumentException("Unknown option " + key);
            }
        }
        var catalog = files.isEmpty() ? ContentLoader.loadBundled() : ContentLoader.load(files);
        for (var fact : facts) if (catalog.fact(fact).isEmpty()) throw new IllegalArgumentException("Unknown seeded fact " + fact);
        var seed = new SaveSnapshot(SaveSnapshot.CURRENT_VERSION, defaultSave.seed(), defaultSave.shrine(), defaultSave.player(),
            equipment, flags, facts, Map.of());
        return walk(catalog, start, seed, out);
    }

    private static int walk(ContentCatalog catalog, ContentId start, SaveSnapshot seed, PrintStream out) {
        var pending = new ArrayDeque<Visit>();
        pending.add(new Visit(start, seed));
        var seen = new HashSet<Seen>();
        int endings = 0, overflow = 0;
        float scale = AccessOptions.maximumTextScale();
        out.printf(Locale.ROOT, "Dialogue preview: %.0f%% text at %dx%d (minimum desktop viewport)%n",
            scale * 100, DialoguePanel.MIN_DESKTOP_WIDTH, DialoguePanel.MIN_DESKTOP_HEIGHT);
        var nameFont = new MetricsFont("value", scale);
        var bodyFont = new MetricsFont("small", scale);
        try {
            while (!pending.isEmpty()) {
                var visit = pending.remove();
                if (!seen.add(new Seen(visit.node(), visit.seed().worldFlags(), visit.seed().discoveredFacts()))) continue;
                if (seen.size() > MAX_STATES) throw new IllegalArgumentException("Preview exceeded " + MAX_STATES + " states");
                var run = new RunProgress(visit.seed());
                var conversation = new DialogueConversation(catalog, visit.node(), run);
                var page = conversation.page();
                out.printf("%s | %s: %s%n", visit.node(), page.speaker(), page.line());
                overflow += check(page, visit.node(), nameFont, bodyFont, out);
                // Each fork starts from exactly the same post-entry state.
                var checkpoint = run.snapshot(seed.player(), 0);
                for (int i = 0; i < page.replies().size(); i++) {
                    var branch = new RunProgress(checkpoint);
                    var fork = new DialogueConversation(catalog, visit.node(), branch);
                    boolean more = fork.confirm(i);
                    out.printf("  %s -> %s%n", page.replies().get(i), more ? fork.currentNode() : "end");
                    if (more) pending.add(new Visit(fork.currentNode(), branch.snapshot(seed.player(), 0)));
                    else endings++;
                }
            }
        } finally {
            nameFont.dispose();
            bodyFont.dispose();
        }
        out.printf("%d states, %d endings, %d overflow warning(s)%n", seen.size(), endings, overflow);
        return overflow == 0 ? 0 : 1;
    }

    private static int check(DialoguePanelState.Page page, ContentId node, BitmapFont name, BitmapFont body, PrintStream out) {
        var limits = DialoguePanel.textLimits(DialoguePanel.MIN_DESKTOP_WIDTH, DialoguePanel.MIN_DESKTOP_HEIGHT, page.replies().size());
        int count = fit(out, node, "speaker", name, page.speaker(), limits.nameWidth(), limits.nameHeight(), false);
        count += fit(out, node, "line", body, page.line(), limits.bodyWidth(), limits.bodyHeight(), true);
        for (int i = 0; i < page.replies().size(); i++) {
            count += fit(out, node, "reply " + (i + 1), body, ">  " + page.replies().get(i),
                limits.replyWidth(), limits.replyHeight(), false);
        }
        count += fit(out, node, "controls", body, DialoguePanel.READY_HINT, limits.footerWidth(), 30, false);
        count += fit(out, node, "reveal hint", body, DialoguePanel.REVEAL_HINT, limits.footerWidth(), 30, false);
        return count;
    }

    private static int fit(PrintStream out, ContentId node, String field, BitmapFont font, String text,
                           int width, int height, boolean wrap) {
        var layout = new GlyphLayout();
        layout.setText(font, text, font.getColor(), width, Align.left, wrap);
        if (layout.width <= width && layout.height - font.getDescent() <= height) return 0;
        out.printf(Locale.ROOT, "  OVERFLOW %s %s: %.1fx%.1f px needed / %dx%d available%n",
            node, field, layout.width, layout.height - font.getDescent(), width, height);
        return 1;
    }

    private static final class MetricsFont extends BitmapFont {
        MetricsFont(String name, float scale) {
            super(new BitmapFontData(new FileHandle("ui/hud-" + name + ".fnt", FileType.Classpath) {}, false),
                new TextureRegion(), true);
            getData().setScale(scale);
        }

        // Measurements need glyph advances and kerning, never GPU texture coordinates.
        @Override protected void load(BitmapFontData data) {}
    }
}

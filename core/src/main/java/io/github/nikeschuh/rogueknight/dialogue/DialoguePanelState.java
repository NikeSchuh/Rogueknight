package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.access.TextReveal;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.List;

/** A single page's reveal and reply selection. No gameplay or rendering dependencies. */
public final class DialoguePanelState {
    public static final int REVEAL_ONLY = -1;
    public record Page(ContentId portrait, String speaker, String line, List<String> replies, ContentId nodeId) {
        public Page(ContentId portrait, String speaker, String line, List<String> replies) {
            this(portrait, speaker, line, replies, null);
        }
        public Page { replies = List.copyOf(replies); }
        int options() { return Math.max(1, replies.size()); }
    }

    private Page page;
    private double elapsed;
    private boolean instant;
    private int selected;
    private int first;

    public DialoguePanelState(Page page) { open(page); }
    public void open(Page next) {
        page = next;
        elapsed = 0;
        instant = false;
        selected = 0;
        first = 0;
    }
    public Page page() { return page; }
    public void advance(double seconds) { elapsed += Math.max(0, seconds); }
    public String text(int speed) { return instant ? page.line() : TextReveal.at(page.line(), elapsed, speed); }
    public boolean revealed(int speed) { return text(speed).equals(page.line()); }
    public int selected() { return selected; }
    public String option(int index) { return page.replies().isEmpty() ? "Continue" : page.replies().get(index); }
    public int options() { return page.options(); }

    public int first(int visible) {
        first = Math.max(0, Math.min(first, options() - visible));
        return first;
    }

    public void move(int delta, int visible) {
        if (delta == 0) return;
        selected = bounded(selected + delta);
        if (selected < first) first = selected;
        else if (selected >= first + visible) first = selected - visible + 1;
    }

    public void scroll(int delta, int visible) {
        first = Math.max(0, Math.min(first + delta, options() - visible));
        selected = Math.max(first, Math.min(selected, Math.min(options() - 1, first + visible - 1)));
    }

    /** The press that completes a line can never also activate a reply. */
    public int confirm(int requested, int speed) {
        if (!revealed(speed)) {
            instant = true;
            return REVEAL_ONLY;
        }
        selected = requested < 0 ? selected : bounded(requested);
        return selected;
    }

    private int bounded(int i) { return Math.max(0, Math.min(i, options() - 1)); }
}

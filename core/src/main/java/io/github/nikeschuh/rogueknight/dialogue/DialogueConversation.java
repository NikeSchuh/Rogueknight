package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.RunProgress;

import java.util.List;

/** Traverses authored nodes and commits choices through the active save's durable progress. */
public final class DialogueConversation {
    private final ContentCatalog catalog;
    private final RunProgress run;
    private DialogueNode node;
    private List<DialogueNode.Reply> replies;
    private boolean replay;
    private boolean finished;

    public DialogueConversation(ContentCatalog catalog, ContentId start, RunProgress run) {
        this.catalog = catalog;
        this.run = run;
        enter(start);
    }

    private void enter(ContentId id) {
        node = catalog.dialogueNode(id).orElseThrow(() -> new IllegalArgumentException("Unknown dialogue node " + id));
        run.applyDialogueEntry(node);
        refresh();
    }

    private List<DialogueNode.Reply> available(boolean committed) {
        if (committed) {
            return node.replies().stream().filter(reply -> run.outcomes().test(node.optionId(reply))).limit(1).toList();
        }
        return node.availableReplies(new DialogueContext(run.discoveries(), run.worldFlags(), run.equipment()));
    }

    private void refresh() {
        replay = run.flag(node.choiceId());
        replies = available(replay);
    }

    public ContentId currentNode() { return node.id(); }

    public DialoguePanelState.Page page() {
        var speaker = catalog.speaker(node.speaker()).orElseThrow();
        var labels = replies.isEmpty()
            ? List.of(node.fallback().next().isPresent() ? "Continue" : "End conversation")
            : replies.stream().map(reply -> replay ? "Replay: " + reply.text() : reply.text()).toList();
        return new DialoguePanelState.Page(speaker.id(), speaker.name(), node.text(), labels, node.id());
    }

    public boolean confirm(int selection) {
        if (finished) return false;
        boolean committed = run.flag(node.choiceId());
        var available = available(committed);
        if (committed != replay || !replies.equals(available)) {
            // A stale row never selects a different reply.
            replay = committed;
            replies = available;
            return true;
        }

        DialogueNode.Destination next;
        if (replies.isEmpty()) next = node.fallback();
        else {
            var reply = replies.get(selection);
            if (!replay && !run.commitDialogueChoice(node, reply)) {
                refresh();
                return true;
            }
            next = reply.target();
        }
        if (next.next().isEmpty()) {
            finished = true;
            return false;
        }
        enter(next.next().orElseThrow());
        return true;
    }
}

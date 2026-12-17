package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Traverses validated authored nodes. Only entering a node or choosing a reply runs effects. */
public final class DialogueConversation {
    private final ContentCatalog catalog;
    private final Supplier<DialogueContext> context;
    private final Consumer<DialogueNode.Effect> apply;
    private DialogueNode node;
    private List<DialogueNode.Reply> replies;
    private boolean finished;

    public DialogueConversation(ContentCatalog catalog, ContentId start, Supplier<DialogueContext> context,
                                Consumer<DialogueNode.Effect> apply) {
        this.catalog = catalog;
        this.context = context;
        this.apply = apply;
        enter(start);
    }

    private void enter(ContentId id) {
        node = catalog.dialogueNode(id).orElseThrow(() -> new IllegalArgumentException("Unknown dialogue node " + id));
        node.effects().forEach(apply);
        replies = node.availableReplies(context.get());
    }

    public DialoguePanelState.Page page() {
        var speaker = catalog.speaker(node.speaker()).orElseThrow();
        var labels = replies.isEmpty()
            ? List.of(node.fallback().next().isPresent() ? "Continue" : "End conversation")
            : replies.stream().map(DialogueNode.Reply::text).toList();
        return new DialoguePanelState.Page(speaker.id(), speaker.name(), node.text(), labels);
    }

    public boolean confirm(int selection) {
        if (finished) return false;
        var available = node.availableReplies(context.get());
        if (!replies.equals(available)) {
            // Do not turn a click on a stale row into a different reply.
            replies = available;
            return true;
        }
        DialogueNode.Destination next;
        if (replies.isEmpty()) next = node.fallback();
        else {
            var reply = replies.get(selection);
            reply.effects().forEach(apply);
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

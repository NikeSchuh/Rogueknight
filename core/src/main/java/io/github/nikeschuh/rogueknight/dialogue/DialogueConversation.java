package io.github.nikeschuh.rogueknight.dialogue;

import io.github.nikeschuh.rogueknight.content.ContentCatalog;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Traverses validated authored nodes. Only entering a node or choosing a reply runs effects. */
public final class DialogueConversation {
    private final ContentCatalog catalog;
    private final Predicate<ContentId> knownFact;
    private final Predicate<ContentId> flag;
    private final Consumer<DialogueNode.Effect> apply;
    private DialogueNode node;
    private List<DialogueNode.Reply> replies;

    public DialogueConversation(ContentCatalog catalog, ContentId start, Predicate<ContentId> knownFact,
                                Predicate<ContentId> flag, Consumer<DialogueNode.Effect> apply) {
        this.catalog = catalog;
        this.knownFact = knownFact;
        this.flag = flag;
        this.apply = apply;
        enter(start);
    }

    private void enter(ContentId id) {
        node = catalog.dialogueNode(id).orElseThrow(() -> new IllegalArgumentException("Unknown dialogue node " + id));
        node.effects().forEach(apply);
        replies = node.availableReplies(knownFact, flag);
    }

    public DialoguePanelState.Page page() {
        var speaker = catalog.speaker(node.speaker()).orElseThrow();
        return new DialoguePanelState.Page(speaker.id(), speaker.name(), node.text(),
            replies.stream().map(DialogueNode.Reply::text).toList());
    }

    public boolean confirm(int selection) {
        DialogueNode.Destination next;
        if (replies.isEmpty()) next = node.fallback();
        else {
            var reply = replies.get(selection);
            reply.effects().forEach(apply);
            next = reply.target();
        }
        if (next.next().isEmpty()) return false;
        enter(next.next().orElseThrow());
        return true;
    }
}

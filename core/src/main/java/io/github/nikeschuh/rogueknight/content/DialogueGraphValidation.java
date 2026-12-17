package io.github.nikeschuh.rogueknight.content;

import io.github.nikeschuh.rogueknight.content.ContentLoader.Location;
import io.github.nikeschuh.rogueknight.dialogue.DialogueNode;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Proves that every authored path, including a committed replay path, can reach an ending. */
final class DialogueGraphValidation {
    private DialogueGraphValidation() {}

    static void validate(Map<ContentId, DialogueNode> nodes, Map<ContentId, Location> locations) {
        var pending = new LinkedHashMap<ContentId, Set<ContentId>>();
        var inbound = new HashMap<ContentId, Set<ContentId>>();
        var finished = new ArrayDeque<ContentId>();
        for (var node : nodes.values()) {
            var next = new LinkedHashSet<ContentId>();
            node.fallback().next().ifPresent(next::add);
            for (var reply : node.replies()) reply.target().next().ifPresent(next::add);
            pending.put(node.id(), next);
            if (next.isEmpty()) finished.add(node.id());
            for (var target : next) inbound.computeIfAbsent(target, id -> new LinkedHashSet<>()).add(node.id());
        }
        while (!finished.isEmpty()) {
            var terminal = finished.remove();
            pending.remove(terminal);
            for (var previous : inbound.getOrDefault(terminal, Set.of())) {
                if (pending.get(previous).remove(terminal) && pending.get(previous).isEmpty()) finished.add(previous);
            }
        }
        if (!pending.isEmpty()) {
            var candidate = pending.keySet().iterator().next();
            var seen = new LinkedHashSet<ContentId>();
            while (seen.add(candidate)) candidate = pending.get(candidate).iterator().next();
            var node = nodes.get(candidate);
            String link = node.fallback().next().filter(pending::containsKey).isPresent()
                ? "fallback" : "reply path";
            throw locations.get(candidate).error(link + " may cycle without a reachable exit: "
                + String.join(" -> ", seen.stream().map(ContentId::value).toList()) + " -> " + candidate);
        }
    }
}

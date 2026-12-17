package io.github.nikeschuh.rogueknight.story;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.ChoiceOutcomes;
import io.github.nikeschuh.rogueknight.save.RunProgress;
import io.github.nikeschuh.rogueknight.world.RoomTravel;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Region rules and ending evidence for the hearth witnesses, independent of bag space. */
public final class WitnessSeals {
    public static final ContentId ASHWICK = new ContentId("rogueknight:region/ashwick");
    public static final WitnessSeals CAMPAIGN = new WitnessSeals(List.of(new Rule(ASHWICK, "Ashwick",
        new ContentId("rogueknight:choice/ashwick-brazier/tend"),
        new ContentId("rogueknight:choice/ashwick-brazier/bank"), RoomTravel.COURTYARD)));

    public record Rule(ContentId region, String name, ContentId firstCommitment, ContentId alternate,
                       ContentId recoveryRoom) {
        public Rule {
            Objects.requireNonNull(recoveryRoom, "recovery room");
            if (!region.value().contains(":region/")) throw new IllegalArgumentException("Expected a region ID");
            if (name == null || name.isBlank()) throw new IllegalArgumentException("Expected a region name");
            var choice = ChoiceOutcomes.parent(firstCommitment);
            if (choice.isEmpty() || !choice.equals(ChoiceOutcomes.parent(alternate)) || firstCommitment.equals(alternate)) {
                throw new IllegalArgumentException("Witness routes must be distinct outcomes of one choice");
            }
        }

        public ContentId seal() {
            return new ContentId(region.value().replace(":region/", ":witness-seal/"));
        }
    }

    private final List<Rule> rules;

    public WitnessSeals(List<Rule> rules) {
        this.rules = List.copyOf(rules);
        var regions = new HashSet<ContentId>();
        for (var rule : this.rules) {
            if (!regions.add(rule.region())) throw new IllegalArgumentException("Duplicate witness region " + rule.region());
        }
    }

    public Optional<Rule> rule(ContentId region) {
        return rules.stream().filter(rule -> rule.region().equals(region)).findFirst();
    }

    /** Also backfills existing runs that had already made the first commitment before seals existed. */
    public List<Rule> awardForCommitments(RunProgress run) {
        var outcomes = run.outcomes();
        return rules.stream().filter(rule -> outcomes.test(rule.firstCommitment()) && award(run, rule)).toList();
    }

    public boolean recover(RunProgress run, ContentId region, ContentId room) {
        return rule(region).filter(rule -> rule.recoveryRoom().equals(room) && run.outcomes().test(rule.alternate()))
            .map(rule -> award(run, rule)).orElse(false);
    }

    private static boolean award(RunProgress run, Rule rule) { return run.awardWitnessSeal(rule.seal()); }

    public boolean earned(RunProgress run, ContentId region) {
        return rule(region).map(seal -> run.flag(seal.seal())).orElse(false);
    }

    public Set<ContentId> endingEvidence(RunProgress run) {
        return rules.stream().filter(rule -> run.flag(rule.seal())).map(Rule::region).collect(Collectors.toUnmodifiableSet());
    }

    public int regionCount() { return rules.size(); }
}

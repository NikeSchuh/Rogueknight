package io.github.nikeschuh.rogueknight.combat;

import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Source;
import io.github.nikeschuh.rogueknight.combat.CombatAttributes.Values;
import io.github.nikeschuh.rogueknight.content.ContentId;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Map;

import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.FAITH;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.Attribute.TECH;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind.EQUIPMENT;
import static io.github.nikeschuh.rogueknight.combat.CombatAttributes.SourceKind.PASSIVE;

/** Runnable test fixture; uses the same modifier model and formulas as the combat kernel. */
public final class CombatStatsFixture {
    record Comparison(Values beforeAttributes, Values afterAttributes, DerivedCombatStats before,
                      DerivedCombatStats after, DerivedCombatStats restored) {}

    private CombatStatsFixture() {}

    static Comparison compare() {
        var attributes = CombatAttributes.forRowan();
        var before = attributes.effective();
        var charm = new Source(EQUIPMENT, new ContentId("rogueknight:slot/charm"));
        var training = new Source(PASSIVE, new ContentId("rogueknight:passive/fixture-training"));
        attributes.put(charm, Map.of(FAITH, 6));
        attributes.put(training, Map.of(TECH, 8));
        var after = attributes.effective();
        attributes.remove(charm);
        attributes.remove(training);
        return new Comparison(before, after, DerivedCombatStats.from(before),
            DerivedCombatStats.from(after), DerivedCombatStats.from(attributes.effective()));
    }

    public static void main(String[] args) {
        display(System.out, compare());
    }

    static void display(PrintStream out, Comparison c) {
        out.println("Rowan: +6 Faith charm and +8 Tech training");
        out.printf(Locale.ROOT, "%-24s %8s %8s%n", "Stat", "Before", "After");
        row(out, "Faith", c.beforeAttributes().faith(), c.afterAttributes().faith());
        row(out, "Tech", c.beforeAttributes().tech(), c.afterAttributes().tech());
        row(out, "Spell power", c.before().spellPower(), c.after().spellPower());
        row(out, "Focus capacity", c.before().focusCapacity(), c.after().focusCapacity());
        row(out, "Device power", c.before().devicePower(), c.after().devicePower());
        row(out, "Trap recovery (ticks)", c.before().trapRecoveryTicks(), c.after().trapRecoveryTicks());
    }

    private static void row(PrintStream out, String name, int before, int after) {
        out.printf(Locale.ROOT, "%-24s %8d %8d%n", name, before, after);
    }
}

# Combat kernel

## Base attributes

| Stat | Sir Rowan's starting value | Intended use |
| --- | ---: | --- |
| Vitality | 10 | Health and durability |
| Agility | 10 | Mobility |
| Faith | 10 | Faith-based abilities |
| Tech | 10 | Tools and techniques |

These are neutral prototype values, in whole points. Current movement uses effective Agility. Health and focus capacity feed Rowan’s resource pools. Stagger resistance reduces buildup; bow timing is ready for future bow actions.

An equipment modifier is keyed by its occupied slot (e.g. `rogueknight:slot/boots`).
Replacing an item replaces that slot's whole bundle of modifiers. A passive uses its own stable ID
(e.g. `rogueknight:passive/devotion`). Equipment and passives are separate kinds, so their IDs cannot
accidentally overwrite each other. Each bundle can add or subtract any of the four stats.

Effective values are calculated from the unchanged base plus each active modifier, clamped
after summing. Removing a source reports whether it existed; removing it again changes nothing.

## Derived physical stats

| Stat | Formula (effective attributes) | At Rowan's base | Range |
| --- | --- | ---: | --- |
| Maximum health | 50 + 5 × min(Vitality, 40) | 100 HP | 50–250 HP |
| Stagger resistance | 2 × min(Vitality, 30) | 20% | 0–60% |
| Walk speed | 80 + 1.6 × min(Agility, 30) | 96 px/s | 80–128 px/s |
| Full bow draw | 30 − floor(min(Agility, 30) / 2) | 25 ticks | 15–30 ticks |

Stagger resistance is a percentage reduction to stagger buildup, not damage.
Bow handling measures the ticks to full draw (60 Hz); higher Agility shortens the draw.
The movement simulation reads effective Agility each tick, still normalizes diagonals,
and retains the same attribute model across room transitions.

## Derived Faith and Tech stats

| Stat | Formula (effective attributes) | At Rowan's base | Range |
| --- | --- | ---: | --- |
| Spell power | 8 + 2 × min(Faith, 40) | 28 | 8–88 |
| Focus capacity | 30 + 3 × min(Faith, 40) | 60 | 30–150 |
| Device power | 10 + 2 × min(Tech, 40) | 30 | 10–90 |
| Trap recovery | 48 − min(Tech, 36) | 38 ticks | 12–48 ticks |

Spell and device power are inputs for future actions, not damage applied directly.
Trap recovery is the number of 60 Hz simulation ticks needed before a trap can be used again.

Run `gradlew.bat :core:compareCombatStats` on Windows or `./gradlew :core:compareCombatStats`
on macOS/Linux to print Rowan's stats before and after a +6 Faith charm and a +8 Tech passive.
This fixture needs no graphics context.

## Damage formula

1. Raw damage = base + sum of each effective attribute multiplied by its coefficient.
   Omitted coefficients are zero. Base damage and coefficients are finite and nonnegative.
2. For physical hits, armor reduction = min(75%, armor / (100 + armor)). For example,
   100 armor halves the hit, and 300 armor reaches the cap. Fire, frost, and sacred bypass
   armor. Apply the target’s matching channel modifier multiplicatively after armor.
3. After all mitigation and vulnerability, round to the nearest whole point (half rounds up). A positive
   landed hit deals at least one point. If raw damage is zero, the result is zero.

Example: 12 base + (8 Agility × 0.5) + (12 Faith × 1.5) = 34 raw damage.
Against 100 armor the final damage is 17. This calculator only computes damage; the hit detector decides whether to apply it.

### Damage channels

Each hit has one channel: physical, fire, frost, or sacred. An omitted channel defaults
to physical. A target's defenses use signed percentages per channel: +50% halves that
channel, −50% increases it by half, and omitted entries are neutral. Valid inputs range
from −100% vulnerability to +75% resistance. Defenses for other channels do not affect
the hit. For example, a 40-point fire hit deals 20 to a fire-resistant target or 60 to a
fire-vulnerable target when they have +50% and −50% fire resistance respectively.

## Resource pools and action costs

Rowan starts with full health and focus from his derived attributes, plus 100 stamina.
Pools clamp drains and recovery to the available points or remaining capacity. Raising a
capacity does not refill it; lowering it clamps the current amount. A joint focus/stamina
cost is all-or-nothing.

Slash costs 18 stamina; dodge costs 25 stamina. The simulation charges on the tick the
action would start, before wind-up or dodge frames. An unaffordable action does not play
or queue itself for later. After a successful start, interrupting the clip does not refund
its cost. Stagger and fall previews cost nothing. Health does not regenerate here; during
ticks with no active action, stamina recovers one point every six ticks and focus one point
every thirty ticks. Pausing pauses recovery.

## Attack phases

An attack advances on fixed simulation ticks through **startup**, **active**, and
**recovery**. Contact fires once on entry to active. Rowan’s authored slash converts to
11 startup, 6 active, and 11 recovery ticks. The phase controls the matching sprite pose.
The converter rounds up cumulative animation boundaries so there is no sub-tick drift.

An affordable dodge can interrupt startup and discard its unreached contact. From the
contact tick until recovery finishes, another slash or dodge is rejected without charging
or queuing it. Forced reactions and lifecycle resets are separate from voluntary cancels.

## Factions and hit detection

Player and enemy factions are mutually hostile. Same-faction actors, neutrals, the
attacker, and defeated targets are excluded. Hit and hurt boxes must overlap with
positive area; sharing just an edge does not count. The resolver can be run on every
active tick and applies the formula to each eligible enemy. Each accepted target's
runtime actor ID is recorded on the attack, so multiple hurtboxes for the same actor,
lingering overlap, and re-entry do not hit twice in that swing. Starting another
swing gives a fresh ledger. Rowan uses the resolver during his active slash against any current combat targets.

### Rowan’s short sword

Attack (left click or J) locks onto the cursor’s world bearing at the input edge.
If the cursor is outside the viewport or directly on Rowan, use his facing.
The slash uses a 36 px, 110° forward arc. Its physical damage is
10 + 0.6 × effective Vitality + 0.8 × effective Agility (24 at starting stats).

A hurtbox center must be within the sector and have an unobstructed segment
from Rowan. Solid Tiled colliders block that segment; the drawn sweep clips
against those same colliders. The development launcher adds two sparring
targets near Ashwick’s entrance, one behind the door leaf, for checking aim,
damage, and blocked strikes. The release launcher does not add these targets.

## Dodge protection

Space pays 25 stamina and locks an eight-way roll direction. With no movement
input it uses Rowan’s facing. The roll moves through the regular foot-box
collision sweep, so it cannot pass through a wall.

Protection is shown by the cyan ring during the tuck and roll poses. At 60 Hz
its window is **ticks 5–13 inclusive** from the start of the dodge. Compression
(ticks 1–4) and rise (ticks 14–21) remain vulnerable. The hit detector checks
protection before marking that target as hit, so a lingering attack that did not
connect can still hit when the protection ends. In the development launcher,
F6 previews an incoming attack through that same hit detector.

## Stagger and recovery grace

A landed hit contributes its stagger strength after Vitality-based resistance.
The prototype test strike uses the health lost as its strength. At 20 buildup,
Rowan staggers, interrupts his current action, and cannot move for 15 ticks
(250 ms). Afterward, 24 ticks (400 ms) of grace guarantee a chance to move or
act again. Hits still deal health damage during these periods but do not add
stagger or restart either timer. Partial buildup starts decaying after 30
quiet ticks. A blocked or dodged hit never contributes.

## Defeat, kill credit, and despawn

The damage resolver marks the hit that reduces a living actor to zero as lethal.
On a fixed tick, hits resolve in simulation order. The first accepted lethal hit
owns the defeat and the single kill credit, even when two attacks land on that same
tick. The lifecycle also ignores duplicate lethal reports for a runtime actor ID.

Enemy defeat and reward events are immediate. The defeated actor stops taking
hits, then a despawn event removes it after 24 ticks (400 ms). Rowan's defeat plays
his fall pose instead of awarding a kill or despawning him. The development targets
show the kill count and despawn; no XP or loot is awarded by this kernel yet.

## Courtyard training dummy

The courtyard has a resettable practice dummy in both desktop launchers.
Aim at the dummy and press E to cycle **Configured → Armored → Vulnerable**.
Armored adds 100 to the configured armor; Vulnerable sets armor to zero and
physical resistance to −50%. Other channel resistances remain authored.
The small turquoise post opposite the dummy is the **Reset training dummy**
interaction: E restores full health and clears the last-hit readout without
changing the chosen defense. Practice defeats never grant a kill or despawn.

In Tiled, configure `dummyHealth`, `dummyArmor`, `dummyPhysical`,
`dummyFire`, `dummyFrost` and `dummySacred` on the courtyard map. Resistances
are signed percentages. The readout shows the last hit’s channel, base,
per-stat contributions, raw damage, armor and channel reductions, final
damage and actual health lost (which can be lower on overkill).

## Enemy perception

Enemy AI can query a shared fixed-tick sensor using its current position and its
home position. Sight requires a clear segment to Rowan within sight range;
solid Tiled walls and pillars block sight just as they block the short sword.
If sight fails, a noisy target in hearing range can still be heard through a wall.
Hearing is separate from sight; stopping behind cover gives no contact.

The leash is measured from the enemy's home, not its current position. It
rejects targets beyond that radius and sends a displaced observer back home
instead of continuing the chase. In the development launcher, F3 shows a
stationary perception scout beside Ashwick's western pillar (112 px sight,
68 px hearing, 128 px leash). This is a sensor preview, not a new hostile AI.

## Short enemy paths

Room navigation uses deterministic four-way A* on 16 px cells. Its centers
and connections must fit the same swept foot box as movement. Each search
expands at most 128 cells and stores at most eight waypoints; longer paths
continue in short segments. Unreachable destinations retry after 12 simulation
ticks without trying to walk through the wall.

Enemies share a configurable per-tick repath budget. Requests rotate in actor-ID
order, and an enemy waits if another body would overlap its next position. In the
development launcher, press **F10** from Ashwick entry to send two preview
walkers through its actual doorway with a budget of one search per tick.

## Enemy combat states

Enemies idle without contact, pursue a sight/hearing destination or return home
when leashed, and telegraph only when they have sight within attack range.
Telegraph locks the target bearing. Execute begins on the first active tick and
emits contact once; recover blocks another attack. A stagger resets the locked
aim and cancels a pending telegraph before its strike can hit.
In the development launcher, press **F11** in Ashwick to try the controller
against a placeholder opponent. It is not the final Bellguard encounter.

## Ground warnings

A telegraph locks its ground footprint at startup. The preview opponent cycles a
wedge, a placed circle, and a narrow lane. The warning fill samples the same
geometry that checks hurtbox centers at impact. Wedges and lanes clip against
walls; a placed circle remains centered where it was marked. The pale bar shrinks
in fixed ticks to contact, then the same footprint flashes while active. Canceling
the telegraph removes the warning without leaving a hit behind.

## Swept projectiles

A non-piercing projectile sweeps its whole step against solid walls and eligible
hostile hurtboxes. Each rectangle is expanded by the shot’s square half-width.
The first collision wins, and walls win ties. Allies, defeated actors, and
invulnerable targets do not stop the shot. Each accepted target impact uses the
standard damage formula once, then the projectile is spent.

In the development launcher, **F12** fires a fast test shot toward the cursor.
Its brief trail and impact spark end at the actual swept contact point.

### Timed floor zones (T052)

A zone uses a world-space ground footprint and samples actor foot pivots each
simulation tick. It emits entry once per visit, a pulse with the current
occupants (possibly empty), and one terminal expiry event. Entrants on a pulse
tick are reported before the pulse. Occupants are deduplicated and sorted by ID;
exiting before a pulse excludes that actor, and re-entry is allowed. Expiry
wins when it coincides with a pulse. Effects are owned by the caller, not by
the zone. Developer F5 places a test circle beneath Rowan that pulses every
90 ticks and expires at tick 250; staying inside costs 6 health per pulse unless
protected. Pause freezes the simulation and changing rooms clears the preview.

### Seeded room encounters (T053)

In Tiled's `spawns` layer, add named rectangles with a string `encounter` ID
from the content catalog. Map-level integer properties `enemyCap` (default 4)
and `safeArrivalRadius` in world pixels (default 64) control the room. Marker
centers at or inside the radius of the actual arrival are skipped, as are
blocked or overlapping footprints. The radius constrains placement, not later
enemy pursuit. The catalog roster is selected without replacement.

Rooms use their own encounter RNG derived from the run seed and room ID.
Stable marker names make the assignment independent of Tiled object order.
On return, still-living enemies are placed again and defeated enemies do not
respawn. The Ashwick courtyard includes a two-enemy watch; F3 names the active
group in development, but the encounter also runs in release builds.

### Boss phases (T054)

Feed each boss encounter's post-hit HP into `BossPhases`. Strictly descending
percentage thresholds fire at or below their marks in order, even when one
hit skips multiple marks. Healing never rolls back the phase. A hit that kills
the boss immediately emits the single terminal clear event without entering
any additional phases. The Ashwick F11 development fight switches to a stronger
attack profile below its 60% threshold. Use F4 to apply a 45-HP test strike
through the standard damage pipeline. Clearing it also uses the existing defeat,
reward and despawn events.

### Starter healing flask (T055)

Press **H** to drink. Rowan starts with three charges, restoring up to 25 HP
per successful drink. Full health, zero health and an empty flask never spend
a charge. Face a shrine and press **E** to refill health and charges and
save the current slot (see [shrine saves](saves.md#shrine-rest-and-manual-save)).
The HUD shows current HP and flask charges. To place another shrine, add a named rectangle
with a prompt and boolean `shrine=true` to a room's Tiled `interactables` layer.

### Hit feedback (T061)

A landed hit flashes briefly and emits a small damage number. Press N to toggle
numbers; the preference is saved locally. Hits produce up to six pixels of
push away from the attack's origin over four ticks. The regular collision sweep
blocks pushes at walls. The stationary practice dummy stays anchored. Repeated
hits replace instead of stacking pushes. Countdown cues draw above other hit
effects and numbers move aside or are omitted when there isn't room.

### Quick slots: longbow, sacred bolt and spring snare

Assign any of the three in **Pause → Ability Loadout**. Aim with the mouse
(or Rowan's facing if the pointer is outside the room) and use the slot's key.

- **Longbow:** hold the assigned key to draw, then release to shoot. Agility
  improves both damage and draw speed. The extra charge damage caps at +6.
  A dodge, stagger, menu, or room change cancels a held draw.
- **Sacred Bolt:** tap the key to spend 12 Focus and raise the casting hand.
  The bolt uses Faith and the sacred damage channel, hits only the first
  hostile, and fizzles at solid geometry.
- **Spring Snare:** aim at a reachable patch of floor and tap to place a
  single-use trap for 10 Stamina. Its mint outline marks the trigger radius;
  Tech increases damage. Two can coexist. Leaving/resetting the room
  removes both; an untouched snare expires after six seconds.

The new quick icons draw at native 16 px. Friendly arrow tails, sacred impact
stars and spring snaps are decorative and never replace enemy warnings.

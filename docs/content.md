# Typed content (T014)

The desktop game loads `core/src/main/resources/content/catalog.json` on startup. It lists bundled JSON files, each of which is an array of records. A record has a `type`, stable namespaced `id`, and display `name`. IDs use lower-case `namespace:path`; slash-separated path segments are allowed. IDs must be unique across all files and record types.

- `enemy`: requires positive integer `maxHealth`.
- `encounter`: requires a non-empty array of enemy IDs in `enemies`. Repeated IDs here represent multiple enemies, not duplicate definitions.

Use `ContentCatalog.enemy(ContentId)` and `ContentCatalog.encounter(ContentId)` for typed lookups. The loader reads all definitions before resolving references, so file order does not affect valid references. Missing or wrong-type references identify the referring file, record name, field, and target ID. Duplicate errors also name the first definition. Invalid bundles fail as a whole; no partial catalog is published. Add any new data file to the manifest and run `:core:test`.

## Seeded simulation streams (T016)

Construct one `RunRandom` per run from its seed. Encounter generation uses `nextEncounterIndex`; weighted rewards use `LootTable.roll`, which consumes only the loot stream. Presentation code may use `nextCosmeticFloat` and can freely add or remove effects without changing encounter or loot draws. Stable domain salts and a fixed ordering for each weighted table are part of reproducible behavior. The same seed and gameplay draws reproduce a run from its start; restoring the middle of a run will also require preserving stream state or replaying those draws. No save serialization or live loot tables are added by this step.

## Campaign manifest (T017)

The [starter manifest](../core/src/main/resources/content/campaign.json) indexes namespaced `regions`, `rooms`, and `actors`. IDs are unique across all three kinds. Regions list room IDs; each room must name its owner region and list its actor IDs (an empty actor list is valid). References must resolve to the right kind, and region membership must agree in both directions. The manifest checks structural dependencies, not whether the maps are playable.

```text
gradlew.bat :core:validateCampaign
gradlew.bat :core:validateCampaign -PcampaignMode=development -PcampaignManifest=path/to/campaign.json
```

On macOS/Linux use `./gradlew`. The default mode is `release`. In development, a declared record with explicit boolean `"placeholder": true` may omit its required links. Provided links are still checked, and dangling IDs are errors in both modes. Release rejects every marked placeholder, even if it is complete or unreferenced.

## Headless test replay (T018)

Run `gradlew.bat :core:verifyTestReplay` (or `./gradlew :core:verifyTestReplay`) to record one second of scripted movement and attack inputs. The command writes `core/build/replays/test-session.json`: version 1, the signed 64-bit run seed, and one input record per fixed tick with movement axes and an attack-press flag. It reloads the file and replays it from a fresh simulation without a renderer or a wall clock. It fails unless final positions, total ticks, attack and strike counts, loot roll counts, and ordered outcomes match the original session. This records a headless test scenario, not saves or arbitrary live desktop runs.

## Journal facts

A `fact-source` gives a piece of evidence a stable ID and readable name.
A `fact` names one or more source IDs and records a plain **observation**, an
optional **interpretation**, and a journal category: `world`, `combat`,
`people`, or `oaths`. Keep the observation to what Rowan can see, hear or read;
keep conclusions separate. For example, warm coals under ash are observable;
why the keeper banked them is an interpretation.

In Tiled, attach a namespaced `factSource` to an interactable. Set
`evidenceMarker=true` to draw a readable scene marker. Keep it within reach
and on the player side of walls. Interacting with a standalone clue records
its evidence and shows a notice without opening dialogue, changing focus,
canceling attacks, or pausing the simulation. The intro brazier also offers
a separate, existing campaign choice.

Each fact is keyed by its stable ID. A new source for a known fact adds its
location and autosaves without duplicating the journal entry; inspecting the
same source again does not require another write. The matching watch tablet in
Ashwick Entry and watch plaque in the courtyard both reveal
`rogueknight:fact/ashwick-defaced-watch-seal`. They work in either order. The
fact's source list describes authored alternatives, not places already visited.

## Dialogue nodes

Register a dialogue file in the content catalog. Each node has a stable ID, an
author-facing name, a speaker ID, line text, and a required fallback. A fallback
is another node ID or the literal "end"; use it when there are no available
replies. Replies have node-local IDs, display text, a target in the same format,
and optional conditions and effects. All listed conditions must pass; omit
"expected" to check for true. Conditions are "fact_known" and "flag_set".
Supported effect data: "set_flag", "clear_flag", and "reveal_fact".
Node effects belong to entering the node; reply effects belong to selecting
that reply, never to rendering or checking eligibility. The loader validates
speaker, target and fact references and does not apply effects.

The bundled "hearth-thread" exchange shows Rowan and Elin with an ordinary
fallback and a follow-up unlocked by knowledge of the Ashwick brazier. It is
now played by inspecting the red thread in Ashwick Courtyard.

The dialogue panel stops world simulation while it owns input. Enter or a
click completes a revealing line without choosing a reply. Use Up/Down,
the wheel or a pointer to browse replies, then Enter or click a visible
reply to confirm it. Escape closes without selecting. The panel respects
the accessibility text-speed and text-scale options. The existing brazier
choice uses the same panel.

Use "decision_made" with a committed choice ID (for example
"rogueknight:choice/ashwick-brazier/bank"), or "item_equipped" with the
equipped item's exact ID. A flag that only marks the decision prompt as
visited cannot stand in for the selected branch. An item in another save or
not equipped does not qualify. If every reply is hidden, the panel offers
the authored fallback, labeled Continue or End conversation. Close and Esc
remain available on every page, even while the line is revealing.

Replies at a node share a stable choice ID. Set "choiceId" explicitly when
the choice is named elsewhere, or keep the ID derived from the node ID.
Each selected option is stored under the choice ID plus its local reply ID.
A replay offers the committed reply without paying its effects again, even
if its original condition has since changed. Node-entry effects have their
own once-per-save receipt. Keep IDs stable across revisions: the selected
reply, receipts, and durable effects are written in one save snapshot.

## Committed outcomes in the world

A choice has exactly one selected child outcome. Doors, other interactables,
and encounter markers can use the Tiled text property "requiresOutcome" with
the complete selected outcome ID. A conditional door stays inspectable when
barred; "barredPrompt" overrides its closed-state hint. Other conditional
props and encounter markers stay inactive until the required result is
committed. Later dialogue's "decision_made" reads the same result. Orphan
outcome flags, or an imported choice with contradictory flags, do not unlock
either branch.

Keep the Ashwick brazier lit to open the watch postern and enable its extra
encounter marker on the courtyard side. Banking the embers leaves the
postern barred. The main courtyard door stays available either way.

## Dialogue graph validation

The catalog rejects unknown speakers, reply targets, and fallback targets.
A node must specify a fallback as a node ID or "end". Every authored path
must terminate, including fallback chains and the path of a reply that has
already been committed. Cycles are rejected even if a different reply can
exit: on replay the other reply may no longer be selectable. Close and Esc
are UI safeguards, not substitutes for a valid story ending.

Declare IDs used by "flag_set", "set_flag", and "clear_flag" as "world-flag"
records. "decision_made" can reference a catalog reply outcome or a
"choice-outcome" declaration for code-authored choices such as the brazier.
Conditions demanding both values of a flag or two outcomes of one choice
are rejected. Diagnostics identify the content file, record, and field or
cycle involved.

## Headless dialogue preview

Run from the repository root:

    gradlew.bat :core:previewDialogue
    gradlew.bat :core:previewDialogue --args="--fact=rogueknight:fact/ashwick-brazier --outcome=rogueknight:choice/ashwick-brazier/bank"

On Linux/macOS, substitute "./gradlew" for "gradlew.bat". With no seeds, the
hearth-thread preview takes the ordinary fallback. The second command explores
every reply unlocked by the fact and the committed choice. Use repeatable
"--flag=namespace:flag/id", "--fact=namespace:fact/id", "--outcome=namespace:choice/choice/option",
"--equip=slot-id=item-id", or "--no-equip=slot-id" to model another save.
"--start=node-id" selects a different starting node. Repeat "--file=path.json"
to load a standalone draft graph and its supporting content instead of the
bundled catalog.

The command forks an in-memory run for each visible reply, applies real choice
effects in each branch, and prints visited speaker lines and endings. It does
not open a window or touch saves. It uses the game's bitmap font metadata,
maximum accessibility scale and minimum desktop viewport to report overflow by
node and field, including wrapped line height and truncated reply width. Text
overflow returns exit code 1; invalid arguments or content return 2.

## Reserved campaign route

`content/campaign-route.json` declares the ten-stop progression after the playable Ashwick chapter.
`CampaignRoute` resolves successors from Ashwick to Black Reliquary and validates the explicit forward
links and one unique dungeon, shrine and boss ID per stop. Those IDs are reservations, not playable
maps or manifest placeholders. They do not relax any existing release checks.
`:core:validateCampaign` checks the route when it sits beside the manifest, and rejects an unknown or
placeholder starting chapter.

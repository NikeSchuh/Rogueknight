# Rogueknight campaign rules (T002)

## Shrines and death

Sir Rowan starts at the opening shrine. Activating a shrine makes it the respawn point for that save. When Rowan dies, he returns to the **last activated shrine**, not necessarily the nearest one.

Death preserves **discoveries and committed choices**. Learned tells, recorded counters, and other journal discoveries stay recorded even if Rowan learned them in a fight he lost. Confirmed route and reward choices stay locked. Cleared encounters remain cleared, and earned rewards stay earned.

**Unfinished encounters reset.** An encounter that wasn't cleared restarts from its initial combat state: enemies respawn at full health, attack timers and phases reset, and temporary hazards and fight-only drops are removed. A reset does not undo a discovery or a confirmed choice. Unclaimed temporary drops do not become permanent rewards.

## New saves

A new save starts at the opening shrine with **no learned knowledge**: no discovered tells, recorded counters, or journal discoveries carried over from other saves. It starts with no committed choices or encounter clears. The player can remember what they learned, but the game does not prefill the journal or unlock anything from another save.

## Acceptance checks

| Scenario | Expected result |
| --- | --- |
| Activate shrine A, then shrine B, and die closer to A | Rowan respawns at B. |
| Learn a tell and confirm a route, then die midway through a fight | The tell and route remain; the unfinished fight resets. |
| Clear one room and die in the next | The cleared room stays cleared; only the unfinished fight restarts. |
| Create a new save after discovering a counter in another save | The new journal has no discovery; the existing save is unchanged. |

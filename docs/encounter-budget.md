# Encounter budget (T157)

A region's room assets are validated when they are loaded. The file and room ID appear in errors. Validate the rules headlessly with `./gradlew :core:test --tests '*EncounterBudgetValidatorTest'`.

## Spawns

- On a named rectangle in the Tiled `spawns` layer with an `encounter` ID, optional `spawnCost` is a positive **int** (default 100, the threat tier's standard enemy cost). Use a higher cost for enemies with higher pressure. It is not a probability.
- Room property `enemyCap` is the existing hard spawn cap. Optional `maxSimultaneousAttackers` is an **int** from 0 to `enemyCap` and defaults to `enemyCap`. The simultaneous limit cannot exceed the tier's count cap from T156. All selected roster members are treated as potential simultaneous attackers; the validator does not assume future AI staggering.
- A group can pick at most its roster size from eligible markers; charge the most expensive such marker set. Add groups together and check both the region tier's weighted budget and attacker limit. Alternate outcomes of one choice are never added together; independently chosen outcomes may coincide. This is a conservative authoring check: it does not discount costs for runtime arrival protection, overlapping markers, or cap truncation, since those should not be used to pass review.
- Missing new properties preserve default behavior. Spawn order, random seed, active enemy behavior and Ashwick layouts are unchanged. As part of the T156 runtime the existing tier standard-cost count cap remains in place even for cheaper markers.

## Blocking hazards

- Optionally add an object layer named `blocking-hazards` containing unique named, unrotated, in-bounds rectangles. Write the actual solid footprint, not its art or warning outline. Put a second named rectangle, `hazard-refuge`, in the `spawns` layer; its center is the designated safe destination. The validator uses Rowan's 16×10 foot box, room bounds and existing solid collision.
- Every unphased hazard can be active concurrently. An optional lowercase text `phase` means that hazard can overlap every unphased hazard and every hazard in that same phase. Different phases must be mutually exclusive in the game. If placements can overlap, use the same phase or leave them unphased. Each resulting combined state must preserve a traversable route from `player` to `hazard-refuge`, not just individually safe rectangles.
- This layer is static validation metadata; it does not spawn or animate hazards. Keep the metadata in sync with actual encounter logic and use normal playtests to verify routes from other entrances or moving actors.

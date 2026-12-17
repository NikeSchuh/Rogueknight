# Rogueknight audio

`AudioBuses` routes sounds and optional streaming tracks through four
independent groups: Music, Ambience, Interface, and Combat. Per-bus gain is
clamped to 0–1; muting does not overwrite that stored gain. Bus changes update
active sources immediately. New muted one-shots are skipped, while a muted
stream keeps its place silently.

In a development game, F1 auditions the four original check sounds in order.
The installed desktop launcher also accepts `--audio-smoke`, which plays each
bus, skips muted Interface, confirms Combat still plays, then replays
Interface at 25% gain. These are check sounds, not a soundtrack.

## Positional cues (T063)

Room cues pan left/right relative to Rowan. Non-boss cues fall off smoothly
outside 24 pixels and are inaudible at 192 pixels. The positional mixer allows
four normal voices and reserves two slots for boss cues. It throttles a cue
repeated by the same emitter, and boss cues temporarily duck normal positional
effects to 20% without changing any saved bus gain. Bus mute still applies.

The existing impact cue now plays on landed combat hits, and the Ashwick
Bellguard plays a distinct tone on telegraph entry. The installed launcher
accepts `--audio-crowd-smoke` to play near, far, and crowded cases in OpenAL.

## Action sounds (T064)

Sword plays on the blade contact frame, even when the swing misses. Impact
plays only when an enemy takes damage. Dodge plays at the start of a paid roll.
Hurt plays only when Rowan loses HP; invulnerability does not trigger it.
All four original PCM effects use the positional combat bus. The former crowd
fixture remains available only to the audio checks.

Start the desktop game with `--half-speed` to run the simulation at half
speed and log each successful cue's simulation tick and timestamp. Playback
keeps the sounds' normal pitch. At half speed, the 10-tick interval between
the logged sword start and contact lasts about one third of a second.

## Footsteps (T065)

Rowan's travel sheet declares footfalls on frames 1 and 3 (zero-based). A
footfall only plays when voluntary movement actually displaces Rowan and the
travel clip is visible. Dodge, knockback, and walking into a solid wall don't
emit footsteps. Pausing, losing focus, or stopping movement cuts any current
step; it doesn't affect other sounds. The ground tile's Tiled `surface=wood`
property selects the wood sample; ordinary ground uses stone. Ashwick Entry
has a small plank section immediately west of Rowan's initial position.

## Interface feedback (T066)

Menu confirmation and pause open use the short rising select cue; backing out
of pause uses the descending cancel cue. Refused attacks, dodges, flask uses,
and interactions without a target use the quieter failed cue. Sound fires when
the input edge is consumed or when the queued action is rejected, never while
a key is simply held. Screen and pause changes suppress held controls until
they are released. The Interface bus owns all three sounds.

## Audio options

Open **Options → Audio** from the title or pause menu. Master multiplies
Music, Ambience, Interface, and Combat, without overwriting their individual
levels or mute flags. Drag a slider or use Up/Down to select and Left/Right
to adjust. Changes preview at the draft level; Enter on a slider plays its
test cue. Use **Apply** to keep all five levels across launches, or **Cancel**
(or Esc) to restore the previous mix. These preferences are shared by all
save slots.

## Slotted combat foley (T117)

A quiet bowstring tension loop starts only for an accepted draw and keeps a
single voice through the hold phase. Release, dodge, stagger, death, menus,
focus loss and room transitions stop that voice without stopping other combat
sounds. Bowstring release, sacred bolt and spring arm cues track the actual
contact events, not the input press. An activated snare plays a separate snap
at its position. The one-shots use the Combat bus with existing distance,
crowd and boss priority rules. `--half-speed` logs the cue's simulation tick.

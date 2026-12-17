# Map scene triggers

Add an optional Tiled object layer named `scene-triggers`. Add named rectangles with a stable lower-case name (letters, digits, hyphens and underscores). Use exactly one text property:

- `dialogueNode`: the namespaced ID of an existing dialogue node.
- `cutscene`: the name of a timeline in `cinematics/`, without the directory prefix or `.json`. For example, `hearth-fixture` loads `cinematics/hearth-fixture.json`.

A trigger activates when Rowan's feet enter its rectangle, including on room arrival. Avoid overlap when possible; overlapping entries use Tiled object order, and do not queue a second scene while Rowan remains inside.

Finishing a dialogue or finishing/skipping a cutscene marks the trigger complete and queues an autosave. The receipt is named `<room-namespace>:flag/map-scene/<room-path>/<rectangle-name>`. Keep the room ID and rectangle name stable across map edits. Dialogue cancellation and failed scenes do not consume the trigger. Rowan must step out and re-enter to retry. An ordinary interactable can still offer an intentional dialogue replay independently.

The room stays loaded during these scenes. Dialogue pauses combat with the normal panel. The cutscene uses its own camera and framebuffer. When either scene returns control, the camera follows Rowan again, and held keys and buttons must be released before gameplay can use them.

Ashwick Courtyard has both examples: Elin's thread dialogue in the west, and the five-second hearth cutaway in the east.

# Rogueknight Art Direction (T003)

The world should feel damp, old, and mostly unlit. Combat should still read at a glance. Use the three references for camera, atmosphere, and value contrast, not for copying character designs, layouts, effects, or UI.

Register all returned art and audio on arrival in the [asset register](asset-register.md).

## What to take from each reference

| Reference | Direction for Rogueknight |
| --- | --- |
| Torchlit crypt | Amber fire picks out columns and worn paving. Keep the fight readable in the middle; let the unused corners fall away into darkness. |
| Foggy temple courtyard | Frame traversable space with stone edges, trees, and mist. Keep fog behind actors and out of attack markers. |
| Green marsh ruins | Use dark olive foliage, moss-covered stones, and cool water to separate land from water. Break up greenery with pale stone and a few bright landmarks. |

## Camera and pixel work

- **High three-quarter view.** Show mostly ground, with visible front faces on walls, steps, and props. Keep verticals upright and use the same angle for actors and scenery. Ground shadows and hit effects follow the feet, not the sprite center. Fade foreground pillars or walls when they obscure Rowan or a tell.
- **Clustered pixels.** Build forms from patches of connected pixels, with a few deliberate chips or highlights. Avoid random single-pixel texture, soft brush shading, and filtered sprites. Use nearest-neighbor sampling and integer scaling where the viewport allows it.
- **Worn stone and moss.** Give the masonry broad flat faces, rounded breaks, chipped edges, and dark recesses. Grow moss in connected patches along damp seams and shaded wall feet, rather than sprinkling green across every tile. Reserve the darkest values for wall bases, voids, and room edges. Doorways and walkable paths must stay readable there.

## Art asset contract (T004)

| Asset | Native size |
| --- | --- |
| Terrain tile | 16 × 16 px |
| Standard actor frame | 32 × 32 px |
| Boss frame | 64 × 64 px |

- **Export:** Use transparent RGBA PNGs with alpha 0 outside the sprite. Export at native size, with a top-left grid origin, no gutters, and no trimming, scaling, or packing rotation. Animation sheets use one action per PNG. Columns are frames, played left to right.
- **Facing:** Each animation PNG has exactly three rows in top-to-bottom order: **south** (row 0), **west** (row 1), **north** (row 2). East uses the west row flipped horizontally at runtime. There is no east row. Frames not referenced by the JSON can stay blank.
- **Foot pivot:** Register all frames and actions for an actor on the same ground-contact point, centered between the feet for a neutral stance (or the base of the body for a floating creature). Use that pivot for placement and depth sorting. Do not recenter on the visible sprite bounds mid-animation. Typical pivots are `[16, 28]` for standard actors and `[32, 58]` for bosses.
- **Coordinates:** Pivots and anchors use integer cell-local pixel-boundary coordinates, measured from the top-left (x right, y down, range 0 to cell size inclusive). For an east frame, mirror both pivot and anchor with `xEast = cellSize - xWest`; y is unchanged. For libGDX's y-up drawing, convert with `yUp = cellSize - y` at load time.

### Animation JSON

Put a same-basename UTF-8 JSON file beside each animation PNG (e.g. `rowan-slash.png` and `rowan-slash.json`). Use version 1. `pivot` is shared by the entire sheet. `rows` contains the three facing arrays; each frame specifies a zero-based `column`, a positive integer `durationMs`, and an `anchors` object (empty when none are needed). Anchors are named attachment points, such as `weapon` or `cast`, not collision boxes. `loop` is true for cyclic actions and false for one-shots.

```json
{
  "version": 1,
  "cellSize": 32,
  "pivot": [16, 28],
  "loop": false,
  "rows": {
    "south": [
      { "column": 0, "durationMs": 110, "anchors": { "weapon": [22, 21] } },
      { "column": 1, "durationMs": 85, "anchors": { "weapon": [25, 24] } }
    ],
    "west": [
      { "column": 0, "durationMs": 110, "anchors": { "weapon": [12, 20] } },
      { "column": 1, "durationMs": 85, "anchors": { "weapon": [6, 21] } }
    ],
    "north": [
      { "column": 0, "durationMs": 110, "anchors": { "weapon": [12, 17] } },
      { "column": 1, "durationMs": 85, "anchors": { "weapon": [8, 12] } }
    ]
  }
}
```

**Review an export:** Check that the PNG dimensions fit three whole rows and that every JSON column is in range. Preview all four facings at native scale. Feet should stay registered across frames, and the second west weapon anchor at `[6, 21]` should land at `[26, 21]` when viewed facing east.

## Texture atlas packing (T011)

Use the `:lwjgl3:packAtlas` Gradle task to pack authored PNGs. Atlases use four pixels of spacing per axis with duplicated edge pixels and padding at the page boundary. Both minification and magnification use nearest filtering, without mipmaps. Rotation and whitespace trimming are disabled to preserve authored frame grids. Keep atlas output separate from the source directory. Use `:lwjgl3:verifyAtlas` to check two adjacent colors in an actual render at integer zoom.

## Clip names and frame budgets (T005)

For ordinary foes, the counts below are **per facing**. Use the same clip names and frame order in all three authored rows. Keep east mirrored from west as specified above. Export filenames as `<actor-id>-<clip>.png` with a matching `.json`.

| Clip name | Frames | Playback | Pose order |
| --- | ---: | --- | --- |
| `idle` | 2 | Loop | Rest, then a small breath or weight shift. |
| `travel` | 4 | Loop | First contact, passing pose, opposite contact, opposite passing pose. |
| `attack-<move-id>` | 3 | Once | Tell (index 0), strike (index 1), recover (index 2). One clip per move; lengthen a tell by changing its duration, not its frame count. |
| `defeat` | 2 | Once | Buckle, then settle. Hold the final pose until the foe is removed. |

### Attack events

An attack event fires **once, on entry to frame index 1** (the second frame, strike). The tell and recover frames do not trigger damage, projectiles, or a new hit. Use the same event index in every facing. In each attack JSON row, add an `event` string only to the strike frame entry. The event belongs to the logical frame entry, not the PNG column: columns may be remapped without moving the trigger. The event is not repeated by rendering the same frame and must still fire if an update advances past the strike frame. If the attack is interrupted before the strike, discard its pending event.

| Foe and move | Clip name | Event and result |
| --- | --- | --- |
| Bellguard: clapper sweep | `attack-clapper-sweep` | Index 1: `clapper-sweep` activates the melee sweep once in the direction of the tell. |
| Fen Scribe: frost line | `attack-frost-line` | Index 1: `frost-line` releases the frost along the lane traced in the tell. |

Rowan's `rowan-attack-slash` has wind-up, cut and recovery, each with a `weapon` hand anchor.
The cut alone has a `bladeContact` tip anchor and a `blade-contact` entry event.
The hand and blade-tip anchors orient with the facing; neither is a damage box.
Bosses that use longer clips must document their event frames separately.

## Metadata validator (T012)

Validate a packed clip without opening a game window:

```text
gradlew.bat :lwjgl3:validateSpriteMetadata -PspriteAtlas=path/to/actors.atlas -PspriteRegion=bellguard-attack-clapper-sweep -PspriteMetadata=path/to/bellguard-attack-clapper-sweep.json
```

On macOS/Linux use `./gradlew`. Use a unique region name with the `-attack-` naming convention for attack clips. The command checks actual page dimensions, whole-frame bounds, pivots, anchors, the three authored facings, timing, and event indices. For ordinary attacks it requires one strike event on the second logical frame in each facing. Boss attacks may use different timings and event indices, but event names and logical indices must agree across facings. Validation reports the offending fields and exits nonzero on rejection.

## Light, color, and combat readability

- **Bright silhouettes.** Give Rowan a pale shoulder and enemies a clear head or weapon edge. A thin selective rim is enough; don't outline every prop. Avoid equally bright flooring beneath a fight.
- **Amber fire.** Torch cores go pale gold, then amber and burnt orange. Keep the warm spill local to nearby surfaces. Suggested accents: `#F3C370` and `#BE6832`.
- **Cool magic.** Use blue-green and pale icy cyan for magic, with a compact bright core and a restrained trail. Suggested accents: `#67C9D8` and `#D1F2F1`. Don't use a cool glow by itself as a warning: anticipation poses, ground shapes, and timing must still read in grayscale.
- Keep critical cues above floor detail and below the actor silhouette. A sweep uses a broad wedge; a dash uses a narrow lane. Torch flicker and fog should never look like either.

## Original designs

| Asset | Design |
| --- | --- |
| **Sir Rowan** | A short, square silhouette in pale steel, with a torn cobalt mantle, a clearly outlined sword hand, and a round offhand shield with an offset brass rivet. The blue folds and pale helmet help distinguish the front, back, and profile at gameplay scale. |
| **Bellguard** | A tall ruined sentinel whose split bell helmet leans to one side. One heavy arm draws a blunt clapper behind its body before the sweep; the leading foot plants first. Use a dull copper body and a bright chipped rim on the helmet. |
| **Fen Scribe** | A low, reed-cloaked creature carrying a slate on its back. It unfolds two long arms before tracing an icy line across the floor. Its spreading silhouette reads differently from the Bellguard's planted windup. |
| **Ashwick Crypt** | A sunken axially laid crypt with offset ribs in the ceiling, amber braziers carved from cracked drain basins, and a shrine shaped like a stone hand cradling a coal. Dark outer aisles frame a broad central fight lane. |
| **Raincourt** | An open temple court with a broken rain chain over a shallow square catchment. White steps and sparse red-brown leaves guide the player through the fog without drawing a bright line across combat space. |
| **Siltbell Fen** | A flooded bell road marked by half-buried stones with square cutouts. Moss collects on the inside corners; cool water reflects hanging reeds and preserves a clear boundary with dry stepping stones. |

## First art check

Mock up one Ashwick Crypt room with Rowan, a Bellguard windup, a mossy doorway, amber braziers, and one cool spell. At gameplay zoom and in grayscale, check that the characters, next safe step, attack direction, and exit read in a single glance. If they don't, simplify the floor and effects before adding detail.

### Runtime clip playback

Authored frame durations stay in milliseconds. Use `ClipPlayer.advanceTicks` in the
60 Hz simulation; it advances using integer subdivisions so tick durations do not drift.
Draw only reads `frameIndex()`. Entry events are returned in order even if the renderer
never draws their frames. A first-frame event fires on the first positive advance and
again on each wrap of a looping clip. One-shot clips complete after the final frame's
full duration and keep that frame visible.

Rowan's `idle` and `travel` sheets ship in `sprites/actors` with their original JSON.
Diagonal travel uses the corresponding north/south row; east mirrors west.
Turning in place keeps the new facing, and Rowan idles if the foot box is blocked.

Rowan's `dodge`, `stagger`, and `fall` are one-shots with four, two, and
three frames per facing. Each uses the idle/travel/slash pivot at [16,28] in
the authored cell. Use a brighter blue fold or torn edge to separate the mantle
from dark ground, even in the low roll and final fall. A fall holds its final pose.

## Title backdrop

The title screen uses a 16:9 hearth illustration: an unoccupied room, a
cool-lit door with Elin's red thread caught in it, and a quiet amber fire.
The center is reserved for the menu. The illustration is fitted with nearest
filtering and does not change the menu's hit areas. Only a small transparent
flame patch animates, so the floor, walls, door and typography stay still.

`title/hearth.json` declares the backdrop size and flame rectangle in
top-left pixel coordinates. Individual RGBA PNGs and frame durations in
milliseconds define one loop. Keep the patch inside the image and avoid a
visible pause or a bright screen-wide pulse at wrap.

### Bow, cast and device preview

The five action sheets use Rowan’s existing 32 px format and foot pivot.
Bow draw and loose are three-frame one-shots; hold is a two-frame loop.
The arrow socket follows the bow and the `release` event occurs on loose frame
index 1. Cast and device placement have separate `hand` and `ground` anchors
and emit `focus-ready` or `device-contact` at index 1. East mirrors west
for both pixels and anchors.

In the development launcher, enable F3 and press B, C or V while Rowan is idle
to audition the bow sequence, cast or placement. The preview shows the authored
anchors and logs action events; it does not fire projectiles, spend resources,
or place devices.

## Villager kit

Cloak, apron and hood are native 32 px sprites with idle and speech loops. Both
clips preserve the [16,28] foot pivot and expose hand and speech anchors. East
mirrors west. Use `GameAssets.villagers().performer(outfit)` to keep independent
animation state per villager. See the [palette guide](villager-palette.md) for
silhouettes and outfit colors. Run `:lwjgl3:verifyVillagerKit` to see the loaded
clips at native pixel scale.

## Armor icons

Iron and stitched leather each have four native 16 px icons: helmet,
chest, leggings and boots. Their silhouette identifies the part; plate
seams and stitches differentiate the materials without relying on hue.
`ui/armor/icons.json` records each part, category and center anchor.
Inventory uses the matching `rogueknight:item/<material>-<part>` ID;
these art references do not grant, equip or balance any items. Run
`:lwjgl3:verifyArmorIcons` to see all eight in the same HUD sockets.

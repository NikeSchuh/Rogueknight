# Villager sprite kit (T123)

Three original civilians for Rogueknight. Each has a distinct silhouette before
color is applied: a low broad cape, a waist-tied apron with downturned sleeves,
or a short pointed hood and diagonal satchel.

These are named art presets for secondary NPCs; using a preset does not place
the NPC in the campaign or assign a dialogue node.

| Preset | Variant and visual role | Garment shadow / body / edge | Accent shadow / body / edge | Skin shadow / body / edge | Hair dark / light |
| --- | --- | --- | --- | --- | --- |
| **Oda Fenwick**, road-hearth keeper | Cloak; plum cape, graying beard, small brass clasp | `#382C3B` / `#624656` / `#997287` | `#744936` / `#BA8455` / `#E7B77A` | `#643C3D` / `#AB785D` / `#E4B390` | `#625657` / `#B9AC9C` |
| **Mera Ward**, kitchen steward | Apron; moss smock, linen knot, burgundy braids | `#30392C` / `#586546` / `#829267` | `#75634D` / `#B2A183` / `#DACEAB` | `#563337` / `#AE6D56` / `#DB9D77` | `#582F37` / `#AE5C49` |
| **Bram Vale**, road courier | Hood; blue-gray peak, ochre satchel, face in shadow | `#243640` / `#426170` / `#73929A` | `#665038` / `#AC8655` / `#DDAD6D` | `#573A46` / `#AE826B` / `#DFB896` | Hidden by the hood |

The outfit and accent ramps are separable. To recolor, replace exact RGB values
across both clips and all facings, keeping the ordering of dark to light.
Preserve the shared outline `#24202A`, boot shades `#484052` and `#79707B`,
and transparent pixels. Use mid-value color for the biggest clothing cluster;
reserve the lightest pixel groups for exposed shoulders, linen and fasteners.
Keep yellows below the pale fire core and blue-gray below cool spell effects.
Check shapes in grayscale on stone, under amber lighting, and against cool fog.
Do not tint the entire sprite to produce a variant; that also tints skin and
mixes up landmarks such as the tied apron and brass clasp.

## Sheets and playback

Assets live in `sprites/villagers/`, with PNG and JSON siblings named
`villager-{cloak,apron,hood}-{idle,speech}`. Each is 64 × 96 RGBA (two
32 × 32 columns and three rows), with no spacers and no partially transparent
pixels. The top-to-bottom rows are south, west, north. Mirror west at runtime
for east. Register every frame on the same foot pivot `[16,28]` in top-left
pixel-boundary coordinates, so the two poses do not slide.

- **Idle:** rest (610 ms), slight inhalation (270 ms), repeat.
- **Speech:** rest (200 ms), open mouth and raised hand (180 ms), repeat
  while the NPC speaks. The back view shows only the hand and shoulder
  movement. Return to idle when the line ends; no gameplay events are emitted.
- **Anchors:** `speech` is the bubble origin at the crown of the head;
  `hand` follows the visible gesturing hand or the resting hand. Mirror both
  anchors with `32 - x`, then flip Y for LibGDX, just as for the foot pivot.

Original Cortex art for Rogueknight. Generated visual exploration informed the
color and silhouette; the shipped frames were drawn from scratch on the native
pixel grid. No third-party artwork or alternate character assets are included.

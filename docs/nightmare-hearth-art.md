# Nightmare hearth plate (T125)

The asymmetric hearth and stitched stonework are new nightmare art, with the
camera registered to the existing waking plate. Cold ash replaces the waking
fire. The unoccupied floor and darker center leave Elin's ivory and Veyr's cool
rim light readable without competing with the caption.

| Asset | Purpose and render order |
| --- | --- |
| `cinematics/nightmare/hearth-plate.png` | Full 320 × 180 RGBA backdrop, opaque. |
| `cinematics/nightmare/hearth-shadow.png` | Full 320 × 180 straight-alpha RGBA overlay. Draw above the backdrop and behind the actors, without additive blending. |

Both plates use nearest filtering, no trim, no atlas padding and no mipmaps.
Place both at world (0,0), centered on the 320 × 180 camera. If compositing the
shadow as a one-frame cutscene sprite, use dimensions 320 × 180, row and
column 0, and a top-left authored pivot of (0,180) at world (0,0).

The following alignment guides use native pixels measured from the top left:

- Door registration window: x 240–313, y 22–149. The right edge of the inner
  frame is near x 304 and the threshold is at y 138. This same crop aligns in
  the original waking plate without a translation.
- Hearth firebox lies around x 15–75, y 79–138. The caption-safe lower band has
  no baked text or overlays; the shadow has zero alpha from y 139 to the bottom.
- Suggested staging feet are around (125,130) for Elin and (187,132) for Veyr,
  equivalent to game-world (125,50) and (187,48). Avoid moving the door or
  cropping either frame during the final cut back to the house.

The original plate was generated for this project using the in-repo waking
plate as a visual registration reference, then reduced to native pixels with
a limited palette. The transparent shadow was authored as separate original
pixel shapes. No external source art was used.

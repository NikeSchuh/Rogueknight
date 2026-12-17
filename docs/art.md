# Rogueknight Art Direction (T003)

The world should feel damp, old, and mostly unlit. Combat should still read at a glance. Use the three references for camera, atmosphere, and value contrast, not for copying character designs, layouts, effects, or UI.

## What to take from each reference

| Reference | Direction for Rogueknight |
| --- | --- |
| Torchlit crypt | Amber fire picks out columns and worn paving. Keep the fight readable in the middle; let the unused corners fall away into darkness. |
| Foggy temple courtyard | Frame traversable space with stone edges, trees, and mist. Keep fog behind actors and out of attack markers. |
| Green marsh ruins | Use dark olive foliage, moss-covered stones, and cool water to separate land from water. Break up greenery with pale stone and a few bright landmarks. |

## Camera and pixel work

- **High three-quarter view.** Show mostly ground, with visible front faces on walls, steps, and props. Keep verticals upright and use the same angle for actors and scenery. Ground shadows and hit effects follow the feet, not the sprite center. Fade foreground pillars or walls when they obscure Rowan or a tell.
- **Clustered pixels.** Start with 32 px tiles and roughly 32–40 px standing characters at native resolution. Build forms from patches of connected pixels, with a few deliberate chips or highlights. Avoid random single-pixel texture, soft brush shading, and filtered sprites. Use nearest-neighbor sampling and integer scaling where the viewport allows it.
- **Worn stone and moss.** Give the masonry broad flat faces, rounded breaks, chipped edges, and dark recesses. Grow moss in connected patches along damp seams and shaded wall feet, rather than sprinkling green across every tile. Reserve the darkest values for wall bases, voids, and room edges. Doorways and walkable paths must stay readable there.

## Light, color, and combat readability

- **Bright silhouettes.** Give Rowan a pale shoulder and enemies a clear head or weapon edge. A thin selective rim is enough; don't outline every prop. Avoid equally bright flooring beneath a fight.
- **Amber fire.** Torch cores go pale gold, then amber and burnt orange. Keep the warm spill local to nearby surfaces. Suggested accents: `#F3C370` and `#BE6832`.
- **Cool magic.** Use blue-green and pale icy cyan for magic, with a compact bright core and a restrained trail. Suggested accents: `#67C9D8` and `#D1F2F1`. Don't use a cool glow by itself as a warning: anticipation poses, ground shapes, and timing must still read in grayscale.
- Keep critical cues above floor detail and below the actor silhouette. A sweep uses a broad wedge; a dash uses a narrow lane. Torch flicker and fog should never look like either.

## Original designs

| Asset | Design |
| --- | --- |
| **Sir Rowan** | A short, square silhouette with a pale mantle over one shoulder, a charcoal half-cape cut diagonally at the hem, and a scuffed round shield with a single offset brass rivet. The mantle and cape make his facing readable without a face close-up. |
| **Bellguard** | A tall ruined sentinel whose split bell helmet leans to one side. One heavy arm draws a blunt clapper behind its body before the sweep; the leading foot plants first. Use a dull copper body and a bright chipped rim on the helmet. |
| **Fen Scribe** | A low, reed-cloaked creature carrying a slate on its back. It unfolds two long arms before tracing an icy line across the floor. Its spreading silhouette reads differently from the Bellguard's planted windup. |
| **Ashwick Crypt** | A sunken axially laid crypt with offset ribs in the ceiling, amber braziers carved from cracked drain basins, and a shrine shaped like a stone hand cradling a coal. Dark outer aisles frame a broad central fight lane. |
| **Raincourt** | An open temple court with a broken rain chain over a shallow square catchment. White steps and sparse red-brown leaves guide the player through the fog without drawing a bright line across combat space. |
| **Siltbell Fen** | A flooded bell road marked by half-buried stones with square cutouts. Moss collects on the inside corners; cool water reflects hanging reeds and preserves a clear boundary with dry stepping stones. |

## First art check

Mock up one Ashwick Crypt room with Rowan, a Bellguard windup, a mossy doorway, amber braziers, and one cool spell. At gameplay zoom and in grayscale, check that the characters, next safe step, attack direction, and exit read in a single glance. If they don't, simplify the floor and effects before adding detail.

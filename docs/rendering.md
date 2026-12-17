# World rendering

Play renders the map, actors, world-space effects, and development geometry into one
640 × 360 RGBA framebuffer. Its camera snaps to world pixels. The play screen owns the
target, reuses it across window resizes, and disposes it when it leaves Play.

The world pass clears its own target. Presentation clears the window to black and
draws the world with nearest filtering and no blending into a centered 16:9 rectangle.
It uses the largest whole scale that fits the **physical** backbuffer; below 640 × 360
it fits the largest exact 16:9 rectangle instead. Mouse positions and HUD anchor
projections convert between logical window coordinates and physical presentation
coordinates, so aiming ignores the same bars you see on a HiDPI display.

Scene2D, menus, and the HUD draw afterward in logical window coordinates, at native
backbuffer density. World-space passes should finish before HUD rendering; a future
lighting pass can operate on the fixed-resolution world separately.

Verification: `./gradlew :core:test :lwjgl3:verifyWorldFramebuffer` (the latter
requires a desktop OpenGL context). The GPU check reads asymmetric test texels to
verify orientation, exact 2× replication, letterboxing, resource reuse across
resizes, and deletion of the framebuffer and its color texture.

## Ambient and point lights

After the world pass, a second 640 × 360 target accumulates smooth RGB point
lights with additive blending. The compositor multiplies world color by
ambient + light (preserving alpha) and uses the same nearest presentation
rectangle. It does not shade Scene2D or the rest of the window-resolution UI.

Map artists can add an optional `lights` object layer with uniquely named
rectangles. The rectangle center is the emitter position, `radius` is measured in
world pixels, `tint` is a six-digit RGB string, and `intensity` is 0–1.
`spellWisp=true` also draws a small blue world sprite. Ashwick Entry shows an
amber brazier west of spawn, two upper wall sconces, and a blue spell wisp east of
spawn. Light overlap adds, even when one light is in the shadow of another.

The room's static rectangle collision layer also marks solid light blockers. At
load time, each light projects only the light-facing edges of rectangles inside
its radius. Its shadow wedges are clipped to the light's bounds and kept in world
coordinates. During the light pass an independent stencil mask cuts out those
wedges for each visible emitter without affecting the other lights or ambient
exposure. A light placed inside or on a collider is suppressed; place sconces on
the open side of the wall. Actors, sprites without collision, and interactable
state are not occluders. Rowan and the camera can move without moving the shadow.

`:lwjgl3:verifyWorldFramebuffer` also compares warm, cool, overlap and ambient
pixels, checks that a window-resolution UI pixel is unaffected, and compares
the same world-space pixels at three camera positions. Only the blocked light
disappears behind the test pillar; a second emitter still reaches the same spot.
In Ashwick Entry, circle the southwest pillar west of the brazier to see the
shadow stay fixed to the floor.

### Emission and combat clarity

A separate 640 × 360 color mask marks shrine runes, hit sparks, and spell-wisp
cores. It uses the same camera as the world buffer and is sampled at native
world-pixel resolution. Emission blends into remaining color headroom with a
maximum contribution of 28% per channel, even when effects overlap. It never
adds room illumination or replaces the pillar's per-light masks.

Foreground actor pixels, warning outlines, and their timers erase the mask
where they draw. A steady one-pixel warning border follows the actual collision
footprint, with a dark outer keyline for contrast even with Reduced Flashes enabled. Reduced Flashes also dims
hit sparks. The HUD still bypasses all world postprocessing.

### Atmospheric fog

Fog rasterizes density into a 160 × 90 target (one quarter of world resolution).
Smooth, stationary banks follow room coordinates, with soft falloff at room edges
and lighter coverage around Rowan. Linear sampling softens the density field only;
world sprites retain nearest-neighbor pixels. Fog mixes the already lit world
toward the room's authored biome tint. Ashwick Entry has slate-blue haze, while
the courtyard has denser green-gray mist.

Set Tiled map properties `fogTint` (six-digit RGB) and `fogDensity` (float from 0
to 0.60) together. Maps without either property remain clear. **Options →
Accessibility → Atmospheric fog** switches it off across saves on this installation.
When off, the density pass is skipped and the world composite bypasses fog.

The effects buffer uses a separate alpha channel to keep complete hazard
footprints, keylines and countdowns above fog without altering emissive protection.
HUD, overlays and menus still draw after the world composite. The OpenGL verifier
checks the 160 × 90 field, gradual falloff, biome tint, marker/UI color preservation,
disable/re-enable behavior and GPU cleanup.

### Optional effects and fallback

**Options → Accessibility → World effects** is a per-installation Full/Low
switch. Full is the default. Low skips the lighting, shadows, emission and fog
passes entirely, keeping the same pixel viewport, play controls, warnings and
HUD. It does not change the separate Atmospheric fog preference.

If a Full shader or render target fails to start, the game logs the cause and
continues using the default SpriteBatch shader. It does not retry each frame.
Low or an application pause releases optional GPU resources; selecting Full
again or resuming allows a clean retry. The world framebuffer remains usable
independently of those optional effects.

`./gradlew :lwjgl3:verifyWorldEffectsFallback` uses real OpenGL to exercise compile
and link failures, resource deletion, Low/Full switching and recreation of the
desktop context. The development launcher accepts `--fail-world-shader` to
reject the fog shader and show the automatic fallback in the actual game.

## Exploration minimap (T149)

The upper-right panel shows visited floor tiles and neighboring wall edges.
Orange crosses mark known shrines; aqua squares mark usable exits whose
interaction prompt has been seen. The ivory arrow follows Rowan's facing.
Large rooms pan around Rowan and the drawing is clipped to the inner frame.
The panel hides while a menu, conversation or cinematic owns input.

See [World map](world-map.md) for the fullscreen view and controls.

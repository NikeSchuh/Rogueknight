# Rogueknight HUD visual contract

Scene2D panels use opaque charcoal (#191719), a warm one-pixel frame and ivory
labels (#F6EBD8). Use `default` for normal labels and `value` for numeric
readouts; `default` buttons use the same label font and palette, with separate
hover, focus, pressed and disabled states. Draw panel backgrounds with
`skin.getDrawable("panel")`.

Labels render at native 16 px, values at 20 px, with nearest filtering and
integer placement. Keep the HUD on a `ScreenViewport`, not the pixel-art world
viewport, so labels retain their size across window changes. Play currently
shows health and flask charges, and only shows the interaction
prompt when one is selected. Debug text stays separate from the Scene2D HUD.

## Ironwork kit (T057)

The 48 px portrait and three 12 px resource strips sit upper-left. The
36 px sword, dodge, and flask sockets sit bottom-left, with key captions and
live flask charges. Hovering a socket opens a nine-patch tooltip directly
above the strip. A selected interaction still appears at the bottom edge.
Health, focus, stamina, and charges come from run state, not the artwork.
The art is drawn at native integer size; only panel centers stretch.

## Live resource readouts (T058)

The upper-left meter block shows exact current/max values alongside the red
health, blue focus and gold stamina fills. Filling and labeling use the same
snapshot of each resource pool. Vitality and Faith change the current health
and focus caps at the next simulation tick: increases keep current points;
decreases clamp them. Stamina keeps its base cap under these modifiers.
In development, F2 toggles a +4 Vitality, +5 Faith test item to check the HUD.

## Action strip (T059)

The bottom-left sockets show keyboard shortcuts, the sword's 18 stamina cost,
the dodge's 25 stamina cost, and current flask charges. The translucent mask
shrinks with the underlying fixed-tick lockout. A full dark mask indicates an
unavailable action such as low stamina, no charges, or full health. Hover for
the reason. Sword startup still allows a dodge cancel, but once the swing
contacts, both sword and dodge stay locked until recovery ends. Flask drinking
has a 12-tick cooldown after successful use.

## Boss HUD (T060)

The top-center bar shows the active boss's name and remaining health. A single
small nameplate follows the boss only while the cursor is over it. The badge
does not show through the letterbox or overlap the boss bar. Both elements are
removed on death, retreat, or room exit without waiting for despawn. Try the
Ashwick Bellguard (F11 in development mode). F4 applies a development test hit.

The dialogue panel reuses the Rowan ironwork portrait. Elin's original
16-pixel portrait is authored as a palette and pixel grid in
ElinPortrait.java; it uses nearest-size integer blocks and no extra texture
or external asset.

The upper-right tracker shows only the active main-route step. Open the
field journal and select Objectives (or press Tab) for directions and a
separate Optional clues list. The next main step is derived from reaching
the courtyard or clearing its watch, not from completing optional leads.
The first courtyard arrival autosaves its milestone without replacing the
last safe player position.

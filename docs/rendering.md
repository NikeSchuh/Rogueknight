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

# Rogueknight

A single-player, top-down action RPG. See the [one-page game brief](docs/game-brief.md) for the combat loop, visual direction, and initial scope.

## Run locally

Install JDK 17 and set `JAVA_HOME` to it. The included Gradle 8.14.3 wrapper verifies the distribution checksum and downloads the build dependencies on first use.

| Task | Windows | macOS / Linux |
| --- | --- | --- |
| Build | `gradlew.bat build` | `./gradlew build` |
| Core JVM tests | `gradlew.bat :core:test` | `./gradlew :core:test` |
| Run | `gradlew.bat :lwjgl3:run` | `./gradlew :lwjgl3:run` |
| Exercise both screen cycles and exit | `gradlew.bat :lwjgl3:run --args=--smoke` | `./gradlew :lwjgl3:run --args=--smoke` |

Core JVM tests run without a display or a libGDX graphics context. Keep simulation logic independent of the desktop launcher so it can be tested here.

The smoke test needs a graphical session with OpenGL. Boot loads packaged assets through libGDX AssetManager before opening the title. Pass `--args=--missing-development-texture` to `:lwjgl3:run` to verify the named checkerboard and missing-asset report without deleting any files. Combine it with `--smoke` to exercise the fallback automatically. Press **Enter** to open the play scaffold, **Esc** to pause or resume, **Enter** while paused to return to the title, or **Esc** from the title to quit. Use WASD or the arrow keys to walk in eight directions (diagonals travel at the same speed), move the mouse to aim, **E** to interact, **left click/J** to attack, and **Space** to dodge. Face or aim at a nearby object to see one highlight and one E prompt. Interact inspects the selected object in the scaffold; an attack plays Rowan’s directional slash; Space rolls in your movement direction (or current facing) and shows a cyan ring while invulnerable. Losing focus pauses Play and clears held keys, mouse buttons, and pending actions. Press Esc after switching back to resume. Its movement runs on a fixed 60 Hz simulation, capped at five ticks per draw; longer stalls drop excess whole ticks. Rendering interpolates between the last two simulation positions. Play uses a 640 × 360 world view, a pixel-snapped follow camera, and black bars outside the world. The world grows in integer steps when space permits, and scales down proportionally on small windows. The mouse readout reports world coordinates only inside the viewport. Run `:lwjgl3:verifyViewportResize` to check projection in a resized desktop window. Play loads [Ashwick's entry room](core/src/main/resources/maps/ashwick-entry.tmx). Its Tiled layers are `ground`, `walls`, `overheads`, `collision`, and `spawns`. The Ashwick blockout has a stone arch, four pillars, a bed, and an open wooden door. The desktop smoke test checks that the 16 px player footprint clears the 48 px passage, and that a route into the open door leaf is blocked by its geometry. Play uses a 16 × 10 px foot box, resolving X then Y against the collision rectangles and the finite map edges. This lets Rowan slide along a pillar while the blocked axis stops. The desktop smoke test checks sliding and edge blocking against the loaded Ashwick map. The center of the required `player` rectangle defines the starting position. A missing player spawn is shown on the title screen with its map path. Upright props and actors draw north to south by their foot positions. Masking props such as the arch fade when they overlap Rowan from the foreground. In Tiled, mark each grouped prop with a cell-aligned rectangle in `depth`, cover its tiles in `uprights` or `overheads`, and set `fade=true` only if it can hide the player. Tiled `interactables` objects are named rectangles with a `prompt` string. The closest-aligned object within 56 px wins, with distance and ID breaking ties. Press E while facing the entry door to visit the test courtyard. Face its return gate and press E to travel back to the named entry spawn. On either arrival, move at least 24 px away from the arrival spot before trying the return door. The slash contact event is wired up, but damage is not implemented yet.

- `core`: game code and libGDX lifecycle.
- `lwjgl3`: LWJGL3 launcher and desktop packaging.
- `docs`: design notes, scope, the [asset register](docs/asset-register.md), the [typed content format](docs/content.md), and the [combat kernel](docs/combat.md).

## Texture atlases

From the repository root, run `gradlew.bat :lwjgl3:packAtlas` on Windows or `./gradlew :lwjgl3:packAtlas` on macOS/Linux. It packs the development textures into `lwjgl3/build/generated/atlases/dev`. Override the input folder, output folder, or atlas name with `-PatlasInput=...`, `-PatlasOutput=...`, or `-PatlasName=...`.

Run `:lwjgl3:verifyAtlas` through the same wrapper to test for color bleed at 1×, 2×, and 4×. This check uses a desktop OpenGL context; `:core:test` does not.

Uses [libGDX 1.14.2](https://libgdx.com/news/2026/05/gdx-1-14-1).

## Development overlay (T028)

Run `gradlew.bat :lwjgl3:runDevelopment --args="--seed=4242 --debug-overlay"` on Windows (use `./gradlew` on macOS/Linux). Press **F3** to toggle. Salmon outlines are map colliders, cyan is Rowan's foot box, and the crosses mark actor and scenery pivots. The readout shows the current map ID, run seed, total tick count, fixed step length, and the most recent measured simulation update. Without `--seed`, a new seed is chosen for each Play session; room transitions preserve it.

The overlay implementation and development launcher are in a separate source set. Normal `:lwjgl3:run`, `:lwjgl3:distZip`, and `:lwjgl3:installDist` do not include or enable the overlay.

In the development launcher, press **F6** to preview an incoming strike, **F7** to preview stagger, **F8** to preview
fall, and **F9** to return to idle. The last fall pose stays visible until reset.
These preview keys are not in the release build. Pausing, losing focus, or changing rooms cancels transient actions and restores the facing-correct idle pose. A fall holds its last frame until reset.

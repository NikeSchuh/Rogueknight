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

The smoke test needs a graphical session with OpenGL. Boot advances automatically to the title. Press **Enter** to open the play scaffold, **Esc** to return to the title, or **Esc** from the title to quit. Combat is not implemented yet.

- `core`: game code and libGDX lifecycle.
- `lwjgl3`: LWJGL3 launcher and desktop packaging.
- `docs`: design notes and scope.

Uses [libGDX 1.14.2](https://libgdx.com/news/2026/05/gdx-1-14-1).

# Rogueknight

A single-player, top-down action RPG. See the [one-page game brief](docs/game-brief.md) for the combat loop, visual direction, and initial scope.

## Run locally

Install JDK 21. The included Gradle wrapper downloads the build dependencies on first use.

| Task | Windows | macOS / Linux |
| --- | --- | --- |
| Build | `gradlew.bat build` | `./gradlew build` |
| Run | `gradlew.bat :desktop:run` | `./gradlew :desktop:run` |
| Render one frame and exit | `gradlew.bat :desktop:run --args=--smoke` | `./gradlew :desktop:run --args=--smoke` |

The smoke test needs a graphical session with OpenGL. The current build is a startup screen, not a playable combat prototype.

- `core`: game code and libGDX lifecycle.
- `desktop`: LWJGL3 launcher and desktop packaging.
- `docs`: design notes and scope.

Uses [libGDX 1.14.2](https://libgdx.com/news/2026/05/gdx-1-14-1).

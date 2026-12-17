# The cottage and bedside scene

**New Game** plays the nightmare, then puts Rowan beside the bed. Press
**Space** or **Esc** during the nightmare to reach the same spot immediately.
**Continue** resumes the saved game without replaying the opening.

Face Elin and press the interact key to discuss the dream. She then explains
why a handbell or chalk would help her investigate. The save records what
Rowan said and which item she takes. The hearth, wedding ribbon and sunlit
door have their own observations. The door offers **Leave for Ashwick**
only after both conversations are finished. If you quit after either
choice, speak to Elin again to pick up the exchange where it left off.
You can close the door dialogue without leaving.

The cottage is a 20 × 12 map of 16 px timber tiles. Its top-left coordinate
system aligns with the nightmare: hearth and bed on the left, arched door
on the right, and a clear aisle across the pale floor. The bedside foot
position is (120,132) from the top in both views: (120,48) in the 180 px
cinematic and (120,60) in the 192 px room.

For a disposable fixture, run `./gradlew :lwjgl3:previewCottage` (Windows:
`gradlew.bat :lwjgl3:previewCottage`) and choose **Continue**.
`:lwjgl3:verifyNightmare` plays the staged dream and wake separately.

Press **Enter** to advance a nightmare beat or **P** to pause it. Closing the
game during the opening leaves the new slot at the bedside.

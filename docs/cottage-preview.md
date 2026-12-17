# Cottage and bedside preview

Run `./gradlew :lwjgl3:previewCottage` (Windows:
`gradlew.bat :lwjgl3:previewCottage`) and choose **Continue**.
This opens a disposable preview save, not a campaign slot. Face Elin and press
the interact key to try Rowan's three responses. It uses the normal save and
dialogue systems; a committed response can be replayed but not changed.

The cottage is a 20 × 12 map of 16 px timber tiles. Its top-left coordinate
system aligns with the nightmare: hearth and bed on the left, arched door
on the right, and a clear aisle across the pale floor. The bedtime feet
are at (120,132) from the top in both views: (120,48) in the 180 px cinematic
and (120,60) in the 192 px room.

The preview does not move the ordinary New Game start or open the cottage
door into the campaign. `:lwjgl3:verifyNightmare` plays the staged dream
and wake as a separate fixture.

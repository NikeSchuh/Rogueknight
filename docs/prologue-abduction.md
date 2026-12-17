# The third toll (T138)

**Real scene, after the morning exchange.** This is the event Rowan's nightmare anticipated, not another dream. The dream ended at the second toll, with Rowan waking at home. In the actual scene the third toll sounds: Veyr takes Elin but does not secure her consent. The prop she chose at breakfast determines what she deliberately leaves for Rowan. Her wedding ribbon and the dream's torn thread are separate images, not substitutes for this clue.

Authored at 60 ticks per second. Intervals below are start-inclusive and end-exclusive. Both variants run 585 ticks (9.75 seconds).

| Shot | Ticks | Direction and audible cue |
|---|---:|---|
| 1. Warm threshold | 0–105 | Echo the nightmare's wide hearth-and-door composition in morning colors. Elin stands ready to leave. At tick 59 the first toll interrupts her everyday farewell. |
| 2. Cold at the door | 105–228 | The warmth fades. A split-crowned figure takes shape in the doorway. Veyr repeats the dream's offer; the second toll lands at tick 174. This is where Rowan expected to wake, but he doesn't. |
| 3. Elin's decision | 228–360 | Hold as Veyr reaches. Elin moves the chosen tool down to the ash line. She either stamps the face of her handbell into the ash or marks an east-pointing arrow in chalk. Her hands and her spoken direction make clear she is not dropping the tool by accident. The mark appears at tick 298. |
| 4. The third toll | 360–453 | On the first tick of this shot the real iron bell sounds; the hand makes contact and Veyr draws Elin through the dark in the doorway. Her refusal echoes the dream: “Thou hast my arm. Thou hast not my word.” The doorway closes on the empty threshold. |
| 5. The sign | 453–585 | Hold on the recovered morning light as Rowan steps toward Elin's mark. The two versions end on the same wide view with their respective marker unobstructed. No fourth toll. |

The playable script files are [handbell](../core/src/main/resources/cinematics/abduction-handbell.json) and [chalk](../core/src/main/resources/cinematics/abduction-chalk.json). Each contains five authored backdrop cuts, captions, audio, exact sprite timing, camera holds and the matching durable clue flag. The Abduction.forRun method is the integration point for the later trigger: it resolves from the completed morning choice, not a held item or a default. Normal playback and skipping produce the same end state. Playback fixtures do not automatically replace the cottage-to-Ashwick transition.

Run `./gradlew :lwjgl3:verifyAbduction` for both rendered versions. Optionally add `-PabductionScreenshots=/path/to/screenshots` for framebuffer captures of the third toll and the aftermath.

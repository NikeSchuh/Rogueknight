# T124: The hearth nightmare

A six-shot, eleven-second prologue storyboard at 60 ticks/second. This is Rowan's fear, not a memory: Elin plans to leave for Ashwick of her own accord. Veyr can seize her arm in the dream but cannot extract the freely sworn vow. Rowan awakens in the couple's house, at the bed by their cold hearth.

| Shot | Inclusive start / exclusive end | Picture and sound | Caption |
| --- | --- | --- | --- |
| 1. Ash | 0–120 / 0.00–2.00 s | Hold on cold ash and an empty hearth. No flame or room tone; a reversed breath rises at tick 58 and ends before Veyr appears. | Rowan: The hearth is cold. Elin, where art thou? |
| 2. Offer | 120–246 / 2.00–4.10 s | Cut to Elin beside the hearth. The black-boned Veyr stands just beyond her. | Veyr: Give me thy word, and I shall make it burn. |
| 3. Seizure | 246–372 / 4.10–6.20 s | Veyr takes Elin by the arm; she pulls back. First bell at tick 326 (5.43 s). | Elin: Thou hast my arm, Veyr. Thou hast not my word. |
| 4. Thread | 372–474 / 6.20–7.90 s | Veyr closes his hand as Elin pulls the red thread free; it snaps at tick 414. Rowan cannot reach her. | Rowan: Let her go. |
| 5. Second stroke | 474–546 / 7.90–9.10 s | Hard cut to an iron bell. Second toll at tick 474; the bell cuts off at tick 543, leaving 50 ms of silence before the wake. | None |
| 6. Waking | 546–660 / 9.10–11.00 s | Smash cut to their house. Rowan jolts awake, sits up, then stands at the bedside anchor from tick 586. The third stroke never sounds. | Rowan: A dream. Yet the hearth is cold. |

New Game plays this timeline. At tick 546 it reaches the wake cue. Natural playback and skipping both enter the same saved cottage snapshot, and the dream adds no facts or campaign flags. Continue opens the saved position directly. The standalone verifier uses the same hearth, actor clips and three-cue mix.

Run `./gradlew :lwjgl3:verifyNightmare` (Windows: `gradlew.bat :lwjgl3:verifyNightmare`)
to watch the authored sequence and verify playback in the cutscene renderer.

The [cottage preview](cottage-preview.md) uses the matching standing position and bedside dialogue.

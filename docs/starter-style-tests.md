# Starter styles on the Ashwick Watch (T119)

Run `./gradlew :lwjgl3:verifyStarterStyles` (Windows: `gradlew.bat :lwjgl3:verifyStarterStyles`) on a desktop with OpenGL. The verifier uses the normal game, assets, save loader, camera, quick-slot input and combat loop. It creates temporary saves and isolated preferences; it does not touch player saves or change live game state to force a result. Read-only test probes sample in-game state after each rendered frame.

Each style gets a fresh Ashwick Courtyard run with seed `-9223372036854775808`, base attributes 10/10/10/10, 100 HP, 60 focus and 100 stamina. Quick Slot 1 comes from the same saved loadout the practice rack uses. No passives, dodge, flask, or attacks from other styles are used. Player character is stationary during damage measurement. The authored dummy gives a controlled baseline; a separate run takes the same style against the west Bellguard in the actual seeded watch encounter. The east Fen Scribe is not a measured target.

- **Controlled baseline:** 150 HP courtyard dummy, configured defense (0 armor, no physical or sacred resistance). All styles start at the same spot 29 world pixels away and aim at the center. Bow fully charges for 30 simulation ticks on each shot.
- **Live target:** 8 HP Bellguard at `watch-west` in the same authored watch group for all four runs. Rowan approaches from the north to within 25 pixels; movement is not timed. Bow uses a quick 12-tick draw; holding a full charge at melee range needlessly risks the telegraphed counterattack.
- **Cadence:** Reapply after nominal input delays of 30 ticks for sword, draw plus 25 ticks for bow, 38 ticks for bolt and 47 ticks for snare. A valid input waits for affordability and an idle action state. This is a fixed playtest cadence, not a theoretical minimum or a recommendation about balance.
- **Measurement:** Kill time is actual 60 Hz simulation ticks from first attack input to 0 target HP, converting at 60 ticks/second. Loss on the last hit is clipped to remaining target HP. Recovery starts from the resource counts on the lethal frame and is sampled on the first frame at least 120 simulation ticks later. The verifier checks exactly one hit per use, actual spending and observed recovery. Tick values can move slightly with draw scheduling and live enemy movement.

## Controlled baseline (native LibGDX, CPU-rendered OpenGL)

| Style | Ordinary damage | Hits to 0 HP | Kill time | At kill (focus / stamina) | First recovery | Recovered after ~2 s (focus / stamina) |
| --- | ---: | ---: | ---: | --- | ---: | --- |
| Practice Sword | 24 HP | 7 | 345 ticks (5.75 s) | 60 / 0 | 23 ticks | +0 / +17 |
| Practice Bow | 22 HP | 7 | 366 ticks (6.10 s) | 60 / 56 | 1 tick | +0 / +20 |
| Practice Focus | 23 HP | 7 | 765 ticks (12.75 s) | 0 / 100 | 18 ticks | +4 / +0 |
| Spring Kit | 13 HP | 12 | 527 ticks (8.78 s) | 60 / 58 | 2 ticks | +0 / +20 |

The focus run had the highest sustained resource pressure here: the 60-focus pool reached zero, and later casts waited for it to regenerate. The sword also reached zero stamina in the dummy run. This comparison does not account for the range and safety advantages of the ranged styles, or for enemies that must walk into a placed snare.

## Live courtyard watch

| Style | Bellguard HP lost | Kill time | At kill (focus / stamina) | First recovery | Recovered after ~2 s (focus / stamina) |
| --- | ---: | ---: | --- | ---: | --- |
| Practice Sword | 8 HP in one hit | 11 ticks (0.18 s) | 60 / 82 | 23 ticks | +0 / +17 |
| Practice Bow | 8 HP in one hit | 18 ticks (0.30 s) | 60 / 86 | 1 tick | +0 / +14 |
| Practice Focus | 8 HP in one hit | 11 ticks (0.18 s) | 48 / 100 | 19 ticks | +4 / +0 |
| Spring Kit | 8 HP in one hit | 10 ticks (0.17 s) | 60 / 91 | 2 ticks | +0 / +9 |

All four styles one-shot the live target at these stats. The live test therefore compares opening impact speed, not sustained damage; the dummy data above distinguish those. The console reports the dummy’s resolved hit before overkill separately; for the live target, only actual life lost is observed. No balancing values were changed.

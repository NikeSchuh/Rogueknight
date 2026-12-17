# Campaign threat tiers

`content/threat-tiers.json` holds ten provisional tiers in the campaign's
existing region order. Ashwick is an introductory chapter outside that list;
it uses the same neutral settings as tier 1 without altering its authored
encounter cap.

| Tier | Region | Enemy health | Enemy damage | Encounter budget |
| --- | --- | ---: | ---: | ---: |
| 1 | Briarwatch | 100% | 100% | 400 |
| 2 | Drowned Fen | 108% | 106% | 420 |
| 3 | Emberworks | 116% | 112% | 440 |
| 4 | Hollowwood | 124% | 118% | 460 |
| 5 | Rimecauseway | 132% | 124% | 480 |
| 6 | Sunken Choir | 140% | 130% | 500 |
| 7 | Brass Meridian | 148% | 136% | 520 |
| 8 | Carrion Heights | 156% | 142% | 540 |
| 9 | Glassmere | 164% | 148% | 560 |
| 10 | Black Reliquary | 172% | 154% | 580 |

The table adds 8 percentage points of health, 6 of damage, and 20 budget
points per step. Health rounds to the nearest whole point. Damage is scaled
before the usual armor and resistance calculation; individual low-damage
hits may round to the same value at adjacent tiers. A standard enemy costs
100 points, so an ordinary room can afford at most four to five enemies
across the initial curve. Its authored cap, eligible spawn markers, room
collision, and safe arrival radius still apply. The budget never creates
additional markers or enemies. Reserved regions do not become playable
just because they have a tier.

Treat these as a first pass. Measure time to kill, damage taken, and the
number of safe recovery windows with representative loadouts before
changing individual regions or encounter mixes.

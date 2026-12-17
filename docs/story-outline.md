# Rogueknight story outline

**Premise.** The hearths that keep the roads warm are going cold. Veyr, the black-boned Skeleton Overlord, offers to relight them all under one rule. To bind the realm to that rule, he needs Princess Elin to swear a vow of her own free will. Sir Rowan follows his wife's trail, expecting to rescue her. She's already working to make Veyr's offer unnecessary.

## The three leads

- **Sir Rowan** is a wandering knight in pale steel and a torn blue mantle. He and Elin are already married. When he is frightened for her, his instinct is to act before he asks. His arc is learning to make room for her decision and doing the work that gives her a choice.
- **Princess Elin**, Rowan's red-haired wife, is the last living Crown Witness. She once inspected the road hearths and knows which towns the palace stopped helping. She wants their heat restored, not her family's authority. She leaves clues, negotiates passage, and recruits people who can tend their own hearths. She is willing to hear Veyr out because the winter is real.
- **Veyr** once tended the winter roads. He watched the crown refuse to share its dwindling fuel, then died waiting for help that had been promised. Now he believes no keeper should be allowed to walk away. His dead can carry fuel and drive people from a road, but only a living promise can give him lasting command over the hearths.

## What makes the vow work

The hearth pact answers only when **Elin understands the terms, can walk away unharmed, and freely says what authority she is granting**. The vow Veyr seeks would give him command of every linked hearth indefinitely: he could keep them burning, but could also close roads and compel their keepers to serve him. Neither kidnapping, a threat to Rowan, forged words, nor their private marriage vow can substitute for Elin's consent. No player dialogue speaks on her behalf. Veyr did not cause the failing hearths: the current winter and years of neglect make his offer tempting. He has to prove it works and let the alternative stand.

## Campaign beats

1. **The empty hearth.** Rowan dreams that Veyr takes Elin, then wakes before the third bell toll. Elin hears him out and chooses a handbell or chalk for her investigation. When the third toll sounds in waking life, Veyr takes her; Elin deliberately leaves a bell mark or chalk arrow for Rowan before he pulls her through the doorway. The abduction gives Veyr no claim to a vow. Rowan follows the sign to Ashwick. See the [five-shot script](prologue-abduction.md).
2. **Ashwick Crypt.** Rowan learns the Bellguard's planted windup and finds two records of the same oath. One opened a hearth; the other, signed under guard, changed nothing. The journal records why. Keep the existing brazier choice small: keep a light for the next traveler or bank the embers for dawn. It is not the realm-binding vow.
3. **Raincourt and Siltbell Fen.** Having slipped Veyr's custody, Elin is interviewing keepers when Rowan reaches Raincourt. They part on purpose: she persuades the towns to help one another while he clears the flooded bell road and tests a local hearth. On the far bank, Veyr relights an isolated hearth without asking for payment. That single warm room makes his promise dangerous because it is credible.
4. **The last hearing.** In the oath chamber, Veyr asks Elin to grant him the whole network. The dungeon boss tests counters taught on the road; winning opens the passage for the keepers, not a way to force an answer. Elin refuses the permanent vow herself. If Rowan secured enough local help, the keepers make separate promises to share fuel for one winter, with no central ruler. Otherwise, Elin and Rowan still leave free, but some outlying roads stay dark until help reaches them. The ending shows who keeps the hearths lit, not how much damage Rowan dealt.

**Writing guardrail.** Let players discover the vow's limits through evidence and choices before Veyr makes his offer. Never reveal that Elin secretly agreed offscreen or turn her refusal into a reward Rowan earns for her.

See the [dialogue style guide](dialogue-style.md) for forms of address, character voices, and modern control text.

### Map scenes

A Tiled object layer named `scene-triggers` may hold named rectangles with
exactly one property: `dialogueNode` (a content ID) or `cutscene` (a relative
name beneath `cinematics/`, without the JSON extension). Rowan's feet enter
the rectangle to start it. A completed conversation or finished/skipped
cutscene writes that room/marker's receipt into the save. Cancelling or
recovering from an error leaves it retryable after stepping out and back in.

Ashwick Courtyard includes a thread-echo dialogue trigger and a hearth
cutaway. Cutscenes use P to pause/resume, Enter to advance a beat, and Space
or Escape to finish early. Gameplay input and camera resume after exit.

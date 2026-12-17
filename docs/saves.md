# Rogueknight save snapshot

The UTF-8 JSON codec is independent of disk storage and the current game scene.
The current snapshot version is 5. v0–v4 saves load through migrations.

| Field | Persistent contents |
| --- | --- |
| `version` | Schema version, an integer; the writer uses version 5. |
| `seed` | Signed 64-bit run seed in decimal-string form to avoid JSON number precision loss. |
| `shrine` | Last activated shrine's stable room and shrine IDs. |
| `player` | Room-local foot coordinates, facing, base attributes, HP, focus, stamina, and flask charges. |
| `inventory` | Optional eight-slot bag and per-room ground drops, with stable instance IDs and resolved properties. |
| `equipment` | Namespaced slot ID to namespaced item ID. |
| `worldFlags` | Namespaced durable flags, including explicit false values. |
| `discoveredFacts` | Set of stable discovery IDs. A new run starts empty. |
| `exploration` | Stable room IDs to unique room-local tiles, using `[x,y]` pairs or horizontal `[x,y,length]` runs. Empty marks a visited room with no known tiles. |

The writer uses stable key and tile order. Decode rejects unsupported versions,
missing or repeated fields, malformed IDs and invalid values, and never mutates
a game session. Unfinished enemies, attacks, transient hazards, and camera
state are intentionally absent; use the [campaign rules](campaign-rules.md)
when restoring a room. The representative fixture is
`core/src/test/resources/saves/minimal-v1.json`.

## Safe on-disk writes (T068)

A slot consists of the requested primary JSON file and a sibling `.bak` file.
The store writes and forces a uniquely named temporary sibling first. Before
committing it, any valid previous primary is copied into a second forced
temporary file and atomically moved to the backup. The new primary is then
atomically replaced. Providers that cannot perform an atomic rename fail
rather than remove or partially overwrite the existing save. Directory sync
is best effort where supported. Use one writer per slot.

Loading starts with the primary. A missing or unreadable primary can fall back
to the last validated backup without changing either file. A newer unsupported
primary is reported instead of being overwritten or automatically rolled back.
Abandoned temporary files are ignored. The test suite interrupts before the
final replace and verifies both recovery from the preserved primary and
fallback from a damaged primary to the backup.

## Version migrations and title diagnostics (T069)

The explicit migration registry upgrades one schema version at a time and
requires each step to advance by exactly one version. The v0 prototype fixture
used an integer seed, visited room IDs without tile details, and no flask or
base stat fields. Its v1 migration preserves the full seed and existing state,
creates empty explored-tile sets for visited rooms, and supplies Rowan's
starter attributes and three flask charges where v0 had no such fields.

The title checks the configured slot read-only. A newer unknown save blocks
entry and shows both version numbers plus an update instruction. It does not
fall back to an older backup or write any file. An older save is migrated in
memory; a later explicit write can use the normal last-good backup path. The
desktop launcher accepts `--save=<path>` to point the title check at a fixture.

## Independent slots (T070)

**New Game** lists three slots. Selecting an occupied slot opens an explicit
overwrite prompt. **Cancel** is selected by default.
**Continue** opens the most recently saved playable slot and is disabled
when none is usable. **Load Game** lists each slot's location, playtime,
and last save in UTC, and opens only a playable save. Use the mouse or
Up/Down (or W/S) and Enter. Esc returns from a submenu. **Options** includes
damage numbers and interface sound preferences; **Quit** closes the game.

Press **K** in play or from pause to save only the active slot. Slot 1
retains the original `slot.json` path and slots 2 and 3 use their own sibling
files and `.bak` backups. A read error affects only that slot.

New saves record an optional play tick count and UTC timestamp in v1.
Older snapshots that predate these fields remain readable: the title shows
unknown playtime and uses the save file's modification time for its date.
Play ticks exclude paused time. Opening existing progress restores the
saved room, feet position, facing, and resources; exploration and durable
flags remain tied to that slot. Unfinished fight state is not written out.

## Shrine rest and manual save

Face an Ashwick shrine and press **E** when **Rest and save** appears. This
tops up health and flask charges, saves the current location, and records the
shrine's ID and room as the respawn checkpoint. Focus and stamina are not
refilled by resting. Pressing **K** saves as before without resting or moving
the checkpoint.

Rest is staged until the active slot's write succeeds. Only then does the
game apply the refill and show **Rested and saved to slot N**. A failed
write leaves the current checkpoint and resources alone and shows an error.

## Death and respawn

After the fall animation, Rowan returns to the last activated shrine, even
if he died in another room. Health, focus, stamina, and flask charges refill.
The Tiled shrine's `respawnSpawn` names a clear rectangle in the room's
`spawns` layer. An obsolete shrine ID falls back to Ashwick's opening spawn.

Ordinary enemies are rebuilt from their encounter definitions. Active attacks,
projectiles, floor zones, and other transient state are cleared. The live
run's discoveries, committed flags, cleared boss flags, and claimed rewards
are not rolled back. An enemy that returns cannot grant its claimed reward
again. Dying does not overwrite the save file; the next manual save or progression autosave records
the retained progress.

## Progress autosaves

New discoveries, committed choices, and dungeon clears queue a save for the
active slot. Events from the same frame are written together. Autosaves keep
the most recent manual save's position and resources while updating durable
progress (including discoveries, exploration, choices, and claimed rewards).
They do not snapshot enemies, attacks, or temporary hazards.

The game also flushes queued progress before a normal window close or return
to the title. A write failure keeps progress queued for retry and never shows
a success message. Force-killing the process cannot run the close handler.
Inspect Ashwick's opening brazier with **E** to try a discovery and a permanent
two-option choice without entering combat.

## Slot confirmations

Select an occupied slot from New Game to request an overwrite. Use a slot's
**Delete** button (or select it and press **Del**) from either picker to request
deletion. Both prompts name the slot and default to **Cancel**; use Left/Right
and a fresh Enter press or click the specific button. Esc cancels the prompt.

Confirmed overwrite writes a fresh run and keeps the previous valid primary
as the last-good backup. A newer unsupported save remains protected from
overwrite. Confirmed deletion removes the primary and its backup, so the slot
cannot reappear on reload. If either file changed after the prompt opened,
the operation is rejected and the picker is refreshed.

## Pause menu

Press **Esc** in play to open **Resume**, **Options**, **Return to Shrine**,
and **Save and Quit**. The simulation stays paused throughout the menu and
its submenus. Both leaving actions name the shrine and default to Cancel.

- **Return to Shrine** returns Rowan to the checkpoint, restores resources, and
  resets ordinary combat without writing a save.
- **Save and Quit** writes current durable progress at that shrine and closes
  the game only if the write succeeds. **Continue** resumes at the shrine
  with full resources, not at the spot where the game was paused. A failure
  keeps the game open with a retryable confirmation.
- **K** still saves Rowan's current position without moving the shrine checkpoint.

## Display options

Open **Options → Display** from the title or pause menu. Choose **Windowed**
or **Fullscreen**, pick a resolution, and apply it. Fullscreen offers modes
reported by the current monitor; windowed sizes are restricted to ones that
fit, plus the active window size. A change reverts after ten seconds unless
you select **Keep Changes**. Escape or **Revert** rolls it back immediately.
Only kept modes are restored at startup; unsupported saved modes are ignored.
The 640 × 360 world remains letterboxed and mouse aim uses the resized world
viewport, rather than the whole window.

## Controls

**Options → Controls** edits the primary keyboard bindings. Choose an action
and press the new key; the change is saved immediately and the HUD labels use
it on the next frame. An occupied key is rejected with the name of its current
action. **Restore Defaults** restores all primary bindings. Arrow keys, Enter,
Esc (menu back), and Delete remain available for menu navigation. Mouse aiming
and left-click attack remain available alongside the keyboard shortcuts.

## Accessibility

**Options → Accessibility** applies changes immediately and remembers them
for this installation. The same settings apply to all its save slots.
Separate installs use separate preference files, based on the launcher
location; they do not depend on the save path.

- **Text scale** changes the menu and HUD font size.
- **Text speed** changes dialogue reveal; **Instant** shows the whole line.
- **Reduced flashes** removes hit flashes and softens ground impact fills,
  without removing attack footprints or timing indicators.
- **Camera shake** changes the strength of the visual camera nudge on damage.
  Zero disables it without changing movement or collision.
- **Visual sound cues** show short captions for key combat sounds, including
  directional boss warnings, even if audio is muted.

## Keyboard and pointer focus

The topmost surface owns every press: gameplay, a menu, or dialogue.
Opening or dismissing a panel consumes the closing press and blocks held
keys and buttons until release. A separate press is required to attack,
choose a reply, or activate a button in the menu underneath. Choices accept
keyboard and pointer input; clicking outside them does not attack. Suspending
dialogue in the pause menu also preserves its current text reveal.

### Field journal

Open the field journal with **U** (rebindable in Controls). Select an entry and press Enter, or click it, to mark it read. A new source for a known fact adds a location without duplicating the entry and marks it unread again. The journal only shows inspected evidence and enemies actually seen in the viewport with no wall blocking line of sight; authored but undiscovered entries stay hidden. Enemy entries show their first sighting location.

The optional v1 journal payload stores observed source/room IDs, first enemy sightings and read IDs per slot. Older saves still open: already-discovered facts appear unread, without guessing where they were found. Journal edits autosave as durable progress, not combat state.

The Bellguard bestiary entry learns its **sweep dodge** counter only after an active sweep overlaps Rowan during dodge invulnerability and the rest of that same swing deals no damage. Simply seeing the tell, dodging a swing that would miss, or reading any journal page does not grant it. Combat does not check journal state. The learned counter and the room where it was performed persist, and the enemy entry becomes unread again.

### Witness seals

The field journal shows earned witness seals out of the configured regions.
Each region's first listed commitment grants its seal immediately. The
alternate outcome makes a local recovery act available instead. In Ashwick,
keep the brazier lit for the seal, or bank it and relight the roadside lantern
in the courtyard. Recovery never changes the original choice or opens the
postern. Both paths use the same durable region claim; they cannot stack or
consume bag space. Existing saves with a qualifying commitment are credited
when opened. The ending can read the set of witnessed region IDs; the ending
scene itself is not part of this step.

## Exploration and landmarks (T148)

Walking records Rowan's foot tile using each map's ground tile dimensions.
Tiled's optional `landmarks` layer uses stable named rectangles with a
`label` property. Entering a rectangle discovers it once for that save and
queues an autosave; ordinary steps accumulate without writing on every tile.
Landmark receipts are per-map world flags. Returning to a room or reloading
restores the recorded tiles and receipts without replaying the discovery.

Version 2 introduced grouping adjacent visited tiles along each row; newer saves retain it.
v1 tile pairs load without losing visits. As with other migrations, opening
an older slot is read-only, and its next save uses the existing last-good
backup path. Older builds see v2 as unsupported rather than treating it as
a damaged v1 save.

## Inventory and world items (T163)

Press **I** (rebindable in Controls) to open the eight-slot bag. Confirm a
source and then a destination to move or swap items. Press **Delete** or use
**Drop item** to place the selected item at Rowan’s feet. Face nearby loot
and use **E** to pick it up. A full bag leaves the item in place. The
Ashwick courtyard holds one test Forge Blade per save.

Version 3 stores the slot placement and ground location of each item.
An instance keeps its UUID and resolved attributes when moved, dropped,
reloaded or picked up again. Older saves migrate with an empty inventory;
equipment uses the separate tab below; merchants are not part of this feature.

## Equipment positions (T164)

From **I**, open **Equipment** with Tab or the on-screen toggle. Select a
bag item first, then confirm a compatible slot to equip or swap. Confirm an
equipped slot with no bag item selected to take it off; a full bag leaves it
equipped. The seven positions are Helmet, Chest, Boots, Leggings, Weapon,
Ring 1 and Ring 2. Two distinct rings of the same kind can be equipped,
but the same instance cannot be present twice. Stats are checked against the gear that would remain after the change.

Version 4 adds equipped instances to the inventory payload; versions 0–3
upgrade without changing stored items. Legacy equipment references remain
available to existing dialogue checks.


## Equipment transactions (T165)

Swapping into an occupied equipment slot sends the old item back to the exact
bag cell the new item came from. This works with a full bag. Taking gear off
without a free cell fails without moving anything. Equipment bonuses apply
only once a piece qualifies; a piece cannot satisfy its own requirements.
Removing or replacing a ring is refused if the remaining gear depends on its
bonus. A refused operation changes neither the bag nor equipped items.

Version 5 recognizes optional resolved attribute bonuses on items. Earlier
items have no bonuses and are migrated without rerolling anything.

## Derived stats and health (T166)

Gear changes rebuild derived stats from the equipped loadout. Health stays at
its current value unless it exceeds a reduced maximum, in which case it is
clamped. Increasing the maximum does not refill the difference. Autosaves
carry any gear-imposed reduction into the checkpoint so removing, re-equipping
and reloading cannot restore the lost health. Shrine rest still heals normally.

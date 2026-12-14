# Real-client acceptance checks

These checks need a real Java client; automated headless results do not substitute for them. Use a backed-up test world.

## Added in alpha.11

1. Install matching Alpha 11 JAR and full Java resource pack. Remove both Stable Keeper prototype overlays to avoid stale texture/model overrides.
2. Visit or admin-spawn all six roles with `/forager npc spawn <role>` (`orin`, `mine_foreman`, `blacksmith`, `arcanist`, `spellweaver`, `stable_keeper`). Inspect the front, back and sides. Check grounding, click alignment, name tags, texture visibility, no missing sprites, and pose while villagers change orientation. Open dialogue, services and merchant GUI.
3. Craft the cowboy hat with four leather (one centered above three across). Confirm recipe book listing, inventory icon, held item and ground item.
4. Right-click to equip, check placement on the head from third person and another player's view, check the front badge faces forward, test walking and turning, and swap to a different helmet. Confirm no armor points. Check slim and standard player models; hat fit, badge orientation and rendering require real-client validation.
5. Restart and check NPCs and worn hats remain. No manual migration should be necessary.

## Added in alpha.10

Use the Alpha 10 JAR and matching Java resource pack together. These checks require a real client; automated headless results do not substitute for them.

1. NPCs: inspect all six roles from multiple angles and while looking up/down. Confirm material textures rather than magenta/black, feet grounded and bodies upright. Open dialogue and trade screens.
2. Sentinel: start an isolated boss test, inspect all body pieces and the feet anchor while it moves. Stop the test afterwards.
3. Wagons: verify no vanilla minecart body appears for the driver, passengers or a second player joining later. Drive on flat ground, one-block steps and slopes. Try a wall or unsupported edge; horse and wagon should stop together. Re-harness a displaced linked horse, then unhitch and verify normal horse movement. Check passengers and cargo across a restart. F5 selects rear third person manually.
4. Spells: cast a direct spell at a cow and hostile mob, then aim at air and at a creature behind a wall. Misses should preserve mana and cooldown. Cast Call Lightning at a creature and a block. The latter is a visual strike, not terrain ignition or area damage. Protected NPCs should not be damaged. Players are damaged only where PvP is allowed (world PvP on, not inside a GriefPrevention PvP safe zone).
5. Evertorch: run `/forager evertorch`; obtain an Ember from tier-one Mine Foreman stock, craft the vertical recipe or use his assembly offer. Test light from either hand at night, cleanup after moving/swapping/logging out and one-charge consumption per valid placement. Blocked placement must not consume a charge. Test the guide's disabled-light notice with the compatibility setting enabled.
6. Robes: verify the present purple/gold art and trims remain intact. Visible recoloring is intentionally deferred. Any stored dye values should remain on existing items.

## Added in alpha.9

Use a backed-up test world. Replace PLAYER with your exact Minecraft username in give commands.

```text
/forager build
/forager doctor
/forager selftest
/forager story
```

Expect the semantic release from `release.json`. A CI build may still show a commit hash as the plugin version.

### Wagon

```text
/forager give PLAYER freight_wagon
/forager give PLAYER horse_harness
/summon minecraft:horse ~ ~ ~ {Tame:1b}
/summon minecraft:villager ~2 ~ ~ {Age:0}
```

Place the wagon. Use the harness on an unoccupied nearby horse. Open wagon controls and choose Drive. Check movement, stepping up and down one block, camera height, and dismounting. Owner: Load villagers and put an identifiable item in each cargo page. Leave far enough that the area unloads, return, and confirm the villagers, eight seats, cargo and horse link survive. Repeat across a chunk border. Restart once while the wagon is loaded and again after leaving it unloaded. Confirm no duplicate parts or passengers.

An attempt to mount the attached horse directly should fail. Choose Unhitch horse with an empty driver seat and confirm the horse can be ridden normally. A different non-admin player must not be able to unhitch it.

### Study

```text
/forager awaken_magic
/forager give PLAYER arcane_workbench
/forager give PLAYER scroll_ember_spark 20
/forager give PLAYER scroll_frostbite
```

Use the Workbench while holding a scroll. Split the Ember Spark stack into many stacks. Both spells must appear once with the correct quantities. Add more than 18 unique scrolls and use More scrolls and Previous scrolls. Learn one and confirm only one is consumed; trying to learn it again retains it. Hold a focus and reopen to check the separate equipped-spell pages.

### Trading and rewards

Visit the Arcane Scholar or Spellweaver. Inspect scroll focus types, mana and all required ranks before buying. Check Blast, Strike and Darkness upgraded wand scrolls. Test normal clicks, shift-clicks, custom shard inputs, three-reagent offers, a full inventory and closing the merchant screen during purchase. Each successful purchase must charge and deliver once. Confirm tier and daily limits still apply.

A newly claimed affinity staff kit should include a matching rank-one spell. Study it and equip it on that staff without affinity upgrades. Check existing claimed rewards are not issued again.

### Assets and finale

Activate the full Java resource ZIP and check its label in the pack list. Inspect open-face hood, robe, leggings, NPC feet/hitboxes and Sentinel in an actual client.

```text
/forager finale test start
/forager finale status
/forager finale test stop
```

The isolated encounter must leave production rewards and unlocks unchanged. Complete a separate multiplayer production acceptance run covering discoveries, excavation, sigil deposits, party activation, victory, rewards and Ancient Forge access.

## Added in alpha.8

Use a backed-up test world. Run commands in game as an operator where required.
Replace YourName with your exact account name.

### Build and clothing

```
/version ForagerLostAges
/forager build
/forager doctor
/forager give YourName arcane_hood
/forager give YourName arcane_robe
/forager give YourName arcane_leggings
/forager inspect
```

Enable only the matching Java resource pack, F3+T, then equip all three clothing pieces.
Check front, back, both sides and first person. The face remains visible. Check
existing enchanted clothing after reconnect: model and slots migrate, enchantments
remain. Inventory icons use the original detailed purple/gold illustrations.

### NPCs, chat and native trades

Stand on level ground; spawn NPCs only if existing village NPCs are unavailable:

```
/forager npc spawn mine_foreman
/forager npc spawn arcanist
/forager npc spawn spellweaver
/forager npc spawn stable_keeper
```

Right-click feet, torso and head. Feet must be grounded and clicking should agree
with the visible body. Enable F3+B to compare vanilla hitboxes. Walk out of range:
chat links must stop opening services. Reconnect/restart and repeat with old NPCs.

Use Trade. Confirm the vanilla merchant interface, correct input/output art and
prices. Buy torches for one emerald. Check exactly one payment and one bundle.
Try shift-click, closing mid-trade, full inventory, insufficient extra reagents,
noncanonical renamed items, and two players with different daily limits. For offers
with three costs, hover the result to see the full price; leave the extra reagent
in your inventory. Confirm daily limits persist through restart.

### Spell preparation

World magic must already be awakened by a generated structure. On a disposable test
world only, an operator may use /forager awaken_magic YourName to accelerate setup.

```
/forager give YourName scroll_ember_spark
/forager give YourName flame_wand
/forager give YourName flame_shard 16
/forager give YourName arcane_workbench
```

Place Workbench. Hold the scroll and use it at the bench to study. Alternatively,
open the scholar's Services with a scroll held and click it in the study list.
Confirm one scroll is consumed once, duplicates retained. Hold the wand and reopen.
Check focus type, required ranks, ready/equipped/active states. Equip Ember Spark;
close the menu and right-click a valid target. Confirm mana changes and cooldown.
Try Fire Bolt before its ranks are met: it must list the exact missing ranks.
Try a staff spell on a wand, full spell capacity, unload and re-equip. Reconnect:
learned spells, affinity ranks and selected spell should persist.

### Wagon and villagers

```
/forager wagon spawn
/forager give YourName horse_harness
/summon minecraft:horse ~ ~ ~3 {Tame:1b}
/summon minecraft:villager ~2 ~ ~ {Age:0}
```

Use the harness on the horse near the wagon. Right-click wagon, choose Drive.
Check WASD forward, reverse, turns, release-to-stop and sneak-to-dismount. Check
first-person camera outside the floor/walls. Test flat ground, one-block rise and
drop, slabs, snow, low ceiling, narrow opening, cliff, water and missing horse.
The horse must not be teleported through an obstruction while the wagon turns.

Owner uses Load villagers or `/forager wagon load`. Villagers must occupy rear
seats, not the driver's seat. They must stay aboard while driving. Use Unload
passengers or `/forager wagon unload`: clear solid ground only, no suffocation.
Restart with a villager aboard and verify its identity/trades survive. Test both
cargo pages and preserve all 108 slots through restart. Another player must not be
able to load/unload the owner's villagers.

### Sentinel

```
/forager finale test start
```

Inspect from all sides. It must be an assembled humanoid, with arms, head and legs
in distinct positions, not a stack of overlapping parts. Compare F3+B with its
collision body. Move around it: visual and actor should follow together. Destroy
six conduits, expose the core and defeat it. This test must grant no production
victory, rewards or Forge unlocks.

```
/forager finale test stop
```

Record screenshots and /forager build output for remaining issues. Automated
server tests cannot establish what the client rendered or the camera felt like.

## Quick test commands

```text
/forager build
/forager doctor
/forager selftest
/forager story
/forager rewards
/forager status
```

For the clothing and gear, replace `PlayerName` with the exact player name:

```text
/forager give PlayerName arcane_hood
/forager give PlayerName arcane_robe
/forager give PlayerName arcane_leggings
/forager give PlayerName surveyor_pick
/forager give PlayerName excavator_pick
/forager give PlayerName delver_pick
/forager give PlayerName delver_silk_pick
```

Equip the hood, chest piece and leggings in their corresponding armor slots. Hold an item and use `/forager inspect` to check its carrier, model, revision and equipment asset. `/forager give` is an admin inventory grant, not a progression trigger.

For an isolated fight, stand in a clear test area with room for the Sentinel and six conduits:

```text
/forager finale test start
/forager finale status
/forager finale test stop
```

The temporary arena is eight blocks in front of the administrator. It uses the real boss mechanics and can hurt players. It does not consume prepared production Sigils, grant FORAGER victory rewards, advance the campaign or open the Ancient Forge. The boss bar is labeled TEST. Defeating it cleans up the test session. Legacy `/forager testmode solo on` is retired to avoid accidentally advancing real shared progress. These commands do not roll back inventory use, ordinary world damage or vanilla achievements. Use a disposable staging snapshot for a full replay.

For normal progression, explore genuine generated structures, recover the four antiquities, discover the marked mine, and contribute through the Ledger with three meaningful contributors. `/forager story` lists all missing finale discoveries. Fill six separate registered Beacons, then use the nearby Plinth's readiness/activation menu. Legendary crafting is in `/forager ancientforge` and requires production victory plus proximity to the registered Ancient Forge doors.

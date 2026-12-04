# Java acceptance test

Use a backed-up test world. Run commands in game as an operator where required.
Replace YourName with your exact account name.

## Build and clothing

```
/version ForagerLostAges
/forager build
/forager doctor
/forager give YourName arcane_hood
/forager give YourName arcane_robe
/forager give YourName arcane_leggings
/forager inspect
```

Enable only the matching alpha.8 pack, F3+T, then equip all three clothing pieces.
Check front, back, both sides and first person. The face remains visible. Check
existing enchanted clothing after reconnect: model and slots migrate, enchantments
remain. Inventory icons use the original detailed purple/gold illustrations.

## NPCs, chat and native trades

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

## Spell preparation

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

## Wagon and villagers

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

## Sentinel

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

# Alpha.9 acceptance checks

Use a backed-up test world. Replace PLAYER with your exact Minecraft username in give commands.

```text
/forager build
/forager doctor
/forager selftest
/forager story
```

Expect semantic release 0.16.0-alpha.9. A CI build may still show a commit hash as the plugin version.

## Wagon

```text
/forager give PLAYER freight_wagon
/forager give PLAYER horse_harness
/summon minecraft:horse ~ ~ ~ {Tame:1b}
/summon minecraft:villager ~2 ~ ~ {Age:0}
```

Place the wagon. Use the harness on an unoccupied nearby horse. Open wagon controls and choose Drive. Check movement, stepping up and down one block, camera height, and dismounting. Owner: Load villagers and put an identifiable item in each cargo page. Leave far enough that the area unloads, return, and confirm the villagers, eight seats, cargo and horse link survive. Repeat across a chunk border. Restart once while the wagon is loaded and again after leaving it unloaded. Confirm no duplicate parts or passengers.

An attempt to mount the attached horse directly should fail. Choose Unhitch horse with an empty driver seat and confirm the horse can be ridden normally. A different non-admin player must not be able to unhitch it.

## Study

```text
/forager awaken_magic
/forager give PLAYER arcane_workbench
/forager give PLAYER scroll_ember_spark 20
/forager give PLAYER scroll_frostbite
```

Use the Workbench while holding a scroll. Split the Ember Spark stack into many stacks. Both spells must appear once with the correct quantities. Add more than 18 unique scrolls and use More scrolls and Previous scrolls. Learn one and confirm only one is consumed; trying to learn it again retains it. Hold a focus and reopen to check the separate equipped-spell pages.

## Trading and rewards

Visit the Arcane Scholar or Spellweaver. Inspect scroll focus types, mana and all required ranks before buying. Check Blast, Strike and Darkness upgraded wand scrolls. Test normal clicks, shift-clicks, custom shard inputs, three-reagent offers, a full inventory and closing the merchant screen during purchase. Each successful purchase must charge and deliver once. Confirm tier and daily limits still apply.

A newly claimed affinity staff kit should include a matching rank-one spell. Study it and equip it on that staff without affinity upgrades. Check existing claimed rewards are not issued again.

## Assets and finale

Activate the full alpha.9 Java resource ZIP and check its label in the pack list. Inspect open-face hood, robe, leggings, NPC feet/hitboxes and Sentinel in an actual client.

```text
/forager finale test start
/forager finale status
/forager finale test stop
```

The isolated encounter must leave production rewards and unlocks unchanged. Complete a separate multiplayer production acceptance run covering discoveries, excavation, sigil deposits, party activation, victory, rewards and Ancient Forge access.

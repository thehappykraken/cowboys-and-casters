# One-time Chapter I admin setup

Build the town, mine, forge interior, plinth room, and boss chamber before these steps. The plugin handles progression after setup.

## 1. Mark the mine

Stand near the intended discovery point inside the mine:

```text
/forager campaign setmine
```

The first player who enters the 18-block radius opens the mine for everyone. No further visitors or relic deliveries are required.

## 2. Place the town NPCs

Stand at each location and use:

```text
/forager npc spawn mine_foreman
/forager npc spawn orin
/forager npc spawn blacksmith
/forager npc spawn arcanist
/forager npc spawn spellweaver
/forager npc spawn stable_keeper
```

## 3. Place interactive stations

Give yourself each object, then place it in the finished admin build:

```text
/forager give @s excavation_ledger
/forager give @s arcane_workbench
/forager give @s equipment_forge
/forager give @s breach_plinth
/forager give @s forge_doors
```

The Arcane Workbench handles shard affinity ranks, learned-scroll spell loading, and selected spells. The Equipment Forge applies equipment ranks. The Ledger accepts community contributions.

Forge Doors place as a four-block-wide, six-block-tall barrier and visual. Leave that volume clear. When the Sentinel is defeated for the first time, the barrier opens permanently.

## 4. Configure the boss chamber

Stand at the center of the combat space:

```text
/forager finale setarena
```

Place six Sigil Beacons around the chamber:

```text
/forager give @s sigil_beacon 6
```

Each beacon accepts one Deepvault Sigil, and only after the four excavation projects are complete. Any eligible explorer may fill any Beacon, including several. Filling the sixth does not start the encounter: players activate the Breach Plinth, which lists what is still missing (mine, excavation, the four structure types and four antiquities discovered, arena, six Beacons, and `campaign.minimum-finale-players` living explorers in the arena, default six) and then starts a ten-second countdown. The countdown is cancelled if readiness is lost.

## 5. Smoke-test admin state

```text
/forager status
/forager finale status
/forager campaign objective
```

Do not use `/forager finale reset` during a live fight unless intentionally recovering the encounter. Reset removes active boss actors but retains deposited Sigils.

## Useful test commands

```text
/forager give @s relic_shard 64
/forager give @s flame_shard 64
/forager give @s flame_wand
/forager grant knowledge @s 50
/forager grant artisan @s 20
/forager grant mastery @s aurelian 50
/forager awaken_magic @s
/forager enchant potency 3
```


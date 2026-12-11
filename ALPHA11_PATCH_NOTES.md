# FORAGER 0.16.0-alpha.11

## Frontier NPCs

All six NPCs use original player-proportioned Java item display models with a shared body design and separate role-specific texture atlases. The Stable Keeper prototype informed the common design. Orin wears an explorer coat, hat and satchel; the Foreman has a lamp helmet and overalls; the Blacksmith has a heavy apron, gloves and hammer; the Arcanist has a blue scholarly outfit, cap, glasses and book; the Spellweaver wears purple/gold robes and an open-face hood; the Stable Keeper wears a Western vest, bandana and cowboy hat. The actor, role IDs, merchant menus, dialogue and progression remain the existing system. Existing tagged NPCs display the new model on resource-pack update; no respawn or world migration required. Models are static item displays, not animated player entities.

The generator `tools/prepare_player_npcs.py` produces these models, texture atlases, item definitions and the cowboy hat. It uses Pillow and NumPy and is optional for contributors editing the artwork. Checked-in output is part of the normal Gradle build; Python dependencies are not required for ordinary asset validation. Existing Sentinel model and all legacy non-NPC assets remain in place.

## Cowboy Hat

A new cosmetic item `forager:cowboy_hat` is crafted from four ordinary leather in a crafting table. Put one leather in the center of the top row and three leather across the row directly under it. Recipe discovery occurs on login. Equip with right-click or place it in the helmet slot. It occupies the helmet slot (it cannot be worn with another helmet), gives no armor bonus, does not take armor damage, and can be swapped normally. It uses a non-armor item with a native head-slot equippable component and a 3D item model, based on the Stable Keeper hat. No custom client mod is required.

Admin test command: `/forager give <player> cowboy_hat 1`. This is a Java visual feature. Bedrock companion remains experimental and does not implement the new NPC/hat visuals.

## Release scope

This pass updates NPC presentation and adds the wearable item. Alpha 10 gameplay and campaign behavior remain the baseline. The previously documented wagon rollback-veto edge case, robe dye rendering, and automatic wagon camera switching remain outstanding. No production world or remote Git repository was modified.

## Install

Stop server and back up existing world/plugin data. Replace the old JAR with the Alpha 11 JAR, keeping exactly one FORAGER plugin in the plugins folder. Datapack is embedded. Update the Java resource ZIP and, if hosted, its SHA-1 and URL. Remove test overlay packs from the client so they cannot override the new models. Run `/forager build` and `/forager doctor`.
